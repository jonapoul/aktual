package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.CategoryRow
import aktual.budget.model.BudgetType
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.toSignedInputText
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AmountField
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.EditorSheet
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.formattedString
import aktual.core.ui.stringLong
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.YearMonth

// packages/desktop-client/src/components/modals/EnvelopeBudgetMenuModal.tsx and
// TrackingBudgetMenuModal.tsx
@Composable
internal fun BudgetSheet(
  month: YearMonth,
  category: CategoryRow,
  actions: ImmutableList<QuickAction>,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val initial = category.budgeted.toSignedInputText()
  val input =
    rememberTextFieldState(initialText = initial, initialSelection = TextRange(0, initial.length))
  val text = input.text.toString()
  val isValid = evaluateKeypadInput(text) != null

  EditorSheet(
    modifier = modifier,
    title = Strings.budgetingEditTitle(category.name, month.stringLong()),
    subtitle =
      Strings.budgetingEditSubtitle(
        category.spent.formattedString(),
        category.balance.formattedString(includeSign = true),
      ),
    cancelText = Strings.commonCancel,
    confirmText = Strings.commonSave,
    canConfirm = isValid,
    onDismiss = onDismiss,
    onConfirm = { if (text != initial) onAction(SetBudget(month, category.id, text)) },
  ) {
    AmountField(modifier = Modifier.fillMaxWidth(), state = input, keypad = true)

    val sheet = this
    QuickActionButtons(
      actions = actions,
      onClick = { action ->
        sheet.close { onAction(ApplyQuickAction(month, category.id, action)) }
      },
    )
  }
}

@Composable
private fun QuickActionButtons(
  actions: ImmutableList<QuickAction>,
  onClick: (QuickAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  // Material pads each button to a 48dp touch target, which widens the gap between rows
  CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Unspecified) {
    AnimatedFlowRow(modifier = modifier.fillMaxWidth(), maxItemsInEachRow = 2) {
      for (action in actions) {
        item(key = action, weight = 1f) {
          AktualButton(
            text = action.string(),
            contentPadding = PaddingValues(4.dp),
            onClick = { onClick(action) },
          )
        }
      }
    }
  }
}

// The per-category entries of upstream's budget menus
internal enum class QuickAction {
  CopyLastMonth,
  Average3,
  Average6,
  Average12,
  CopyToYearEnd,
  Template;

  companion object {
    // Upstream only offers copying to the year end for tracking budgets
    fun available(type: BudgetType, templates: Boolean): ImmutableList<QuickAction> =
      entries
        .filter { it != CopyToYearEnd || type == Tracking }
        .filter { it != Template || templates }
        .toImmutableList()
  }
}

@Composable
internal fun QuickAction.string(isGroup: Boolean = false): String =
  when (this) {
    CopyLastMonth -> Strings.budgetingCopyLastMonth
    Average3 -> Strings.budgetingAverage3
    Average6 -> Strings.budgetingAverage6
    Average12 -> Strings.budgetingAverage12
    CopyToYearEnd -> Strings.budgetingCopyYearEnd
    Template ->
      if (isGroup) Strings.budgetingTemplateOverwriteGroup else Strings.budgetingTemplateOverwrite
  }

private class QuickActionsProvider : ColorParamsProvider<BudgetType>(Envelope, Tracking)

@Preview
@Composable
private fun PreviewQuickActionButtons(
  @PreviewParameter(QuickActionsProvider::class) params: ColorParams<BudgetType>,
) =
  PreviewWithColorParams(params, isModal = true) {
    QuickActionButtons(actions = QuickAction.available(this, templates = true), onClick = {})
  }

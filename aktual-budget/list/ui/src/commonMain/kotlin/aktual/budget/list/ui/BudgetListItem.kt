package aktual.budget.list.ui

import aktual.budget.list.vm.BudgetOwner
import aktual.budget.model.Budget
import aktual.core.icons.AktualIcons
import aktual.core.icons.Key
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.lineHeights
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowShape
import aktual.core.ui.SwipeAction
import aktual.core.ui.SwipeToReveal
import aktual.core.ui.contrastingTextColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf

/**
 * actual/packages/desktop-client/src/components/manager/BudgetList.tsx
 *
 * Keep in sync with [ShimmerBudgetListItem]
 */
@Composable
internal fun BudgetListItem(
  budget: Budget,
  owner: BudgetOwner?,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onClickOpen: () -> Unit,
  onClickDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val deleteBackground = colors.errorText
  SwipeToReveal(
    actions =
      persistentListOf(
        SwipeAction(
          text = Strings.budgetDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          onClick = {
            onOpenChange(false)
            onClickDelete()
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) {
    BudgetListItemRow(
      budget = budget,
      owner = owner,
      onClick = { if (isOpen) onOpenChange(false) else onClickOpen() },
    )
  }
}

@Composable
private fun BudgetListItemRow(
  budget: Budget,
  owner: BudgetOwner?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CardRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp),
    onClick = onClick,
    horizontalArrangement = Arrangement.Start,
    verticalAlignment = CenterVertically,
  ) {
    val description = budgetDescription(budget)

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = budget.name,
        fontSize = textSizes.large,
        fontWeight = W700,
      )

      BudgetStateText(state = budget.state)

      if (owner != null) {
        Text(
          modifier = Modifier.padding(top = 4.dp),
          text = Strings.listBudgetsOwner(ownerName(owner)),
          style = typography.bodySmall,
          color = colors.textSecondary,
          fontSize = textSizes.small,
        )
      }

      Text(
        modifier = Modifier.padding(top = 4.dp),
        text = description,
        style = typography.bodySmall,
        color = colors.textTertiary,
        fontSize = textSizes.tiny,
        lineHeight = lineHeights.small,
      )
    }

    if (budget.encryptKeyId != null) {
      Icon(
        modifier = Modifier.size(13.dp),
        imageVector = AktualIcons.Key,
        contentDescription = description,
        tint = if (budget.hasKey) colors.formLabelText else colors.buttonNormalDisabledText,
      )
    }
  }
}

@Composable
private fun ownerName(owner: BudgetOwner) =
  when (owner) {
    is Named -> owner.name
    Server -> Strings.listBudgetsOwnerServer
    Unassigned -> Strings.listBudgetsOwnerUnassigned
  }

@Composable
private fun budgetDescription(budget: Budget) =
  when {
    budget is Unknown -> Strings.listBudgetsOffline
    budget.encryptKeyId == null -> Strings.listBudgetsUnencrypted
    budget.hasKey -> Strings.listBudgetsEncryptedWithKey
    else -> Strings.listBudgetsEncryptedWithoutKey
  }

@Preview
@Composable
private fun PreviewBudgetListItem(
  @PreviewParameter(BudgetListItemProvider::class) params: ColorParams<BudgetListItemParams>,
) =
  PreviewWithColorParams(params) {
    BudgetListItem(
      modifier = width?.let { w -> Modifier.width(w) } ?: Modifier.fillMaxWidth(),
      budget = budget,
      owner = owner,
      isOpen = false,
      onOpenChange = {},
      onClickOpen = {},
      onClickDelete = {},
    )
  }

private data class BudgetListItemParams(
  val budget: Budget,
  val width: Dp? = null,
  val owner: BudgetOwner? = null,
)

private class BudgetListItemProvider :
  ColorParamsProvider<BudgetListItemParams>(
    BudgetListItemParams(PreviewBudgetSynced),
    BudgetListItemParams(PreviewBudgetSynced, width = 300.dp),
    BudgetListItemParams(PreviewBudgetBroken),
    BudgetListItemParams(PreviewBudgetSynced, owner = BudgetOwner.Named("Bob Smith")),
  )

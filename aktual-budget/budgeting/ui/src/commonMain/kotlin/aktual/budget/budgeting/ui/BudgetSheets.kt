package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.BudgetState
import aktual.budget.budgeting.vm.BudgetSummary
import aktual.budget.budgeting.vm.CategoryRow
import aktual.budget.budgeting.vm.GroupRow
import aktual.budget.budgeting.vm.MonthBudget
import aktual.budget.budgeting.vm.category
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.toInputText
import aktual.core.icons.AktualIcons
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.l10n.Strings
import aktual.core.model.unaryPlus
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AmountField
import aktual.core.ui.BottomSheetListItem
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.EditorSheet
import aktual.core.ui.HostedSheet
import aktual.core.ui.OnAction
import aktual.core.ui.formattedString
import aktual.core.ui.formattedText
import aktual.core.ui.redacted
import aktual.core.ui.stringLong
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color.Companion.Unspecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.YearMonth

/** Which sheet the budget screen is showing, for one month and maybe one category */
@Immutable
internal sealed interface SheetRequest {
  val month: YearMonth

  value class EditSheet(override val month: YearMonth, val category: CategoryId) : SheetRequest

  // The balance actions on compact widths. Expanded widths use a popup menu instead
  value class BalanceSheet(override val month: YearMonth, val category: CategoryId) : SheetRequest

  value class TransferSheet(override val month: YearMonth, val category: CategoryId) : SheetRequest

  value class CoverSheet(override val month: YearMonth, val category: CategoryId) : SheetRequest

  value class SummarySheet(override val month: YearMonth) : SheetRequest

  value class HoldSheet(override val month: YearMonth) : SheetRequest

  value class TransferAvailableSheet(override val month: YearMonth) : SheetRequest

  value class CoverOverbudgetedSheet(override val month: YearMonth) : SheetRequest

  // A group's menu on compact widths. Expanded widths use a popup menu instead
  value class GroupSheet(
    override val month: YearMonth,
    val group: CategoryGroupId,
    val menu: GroupMenu = Options,
  ) : SheetRequest

  // Picks which overspent category to cover, from the overspending banner
  value class OverspentSheet(override val month: YearMonth) : SheetRequest

  // A dialog rather than a sheet, as the action changes every category
  value class ConfirmMonthSheet(override val month: YearMonth, val action: MonthAction) :
    SheetRequest
}

// Options renames, hides or deletes the group, Budget fills in its categories' budgets
internal enum class GroupMenu {
  Options,
  Budget,
}

@Composable
internal fun BudgetSheets(
  request: SheetRequest,
  state: BudgetState.Loaded,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) {
  val budget = state[request.month] ?: return
  val month = request.month
  val envelope = budget.summary as? Envelope
  val quickActions = QuickAction.available(state.type, state.templatesEnabled)

  when (request) {
    is EditSheet ->
      budget.category(request.category)?.let { category ->
        BudgetSheet(month, category, quickActions, onAction, onDismiss)
      }

    is BalanceSheet ->
      budget.category(request.category)?.let { category ->
        BalanceMenuSheet(month, budget, category, state.type, onAction, onDismiss)
      }

    is TransferSheet ->
      budget.category(request.category)?.let { category ->
        TransferBalanceSheet(month, budget, category, onAction, onDismiss)
      }

    is CoverSheet ->
      budget.category(request.category)?.let { category ->
        CoverBalanceSheet(month, budget, category, onAction, onDismiss)
      }

    is SummarySheet -> SummarySheet(month, budget.summary, onAction, onDismiss)

    is HoldSheet -> envelope?.let { HoldBudgetSheet(month, it, onAction, onDismiss) }

    is TransferAvailableSheet ->
      envelope?.let { TransferAvailableBudgetSheet(month, budget, it, onAction, onDismiss) }

    is CoverOverbudgetedSheet ->
      envelope?.let { CoverOverbudgetedBudgetSheet(month, budget, it, onAction, onDismiss) }

    is GroupSheet -> GroupMenuSheet(budget, request, quickActions, onAction, onDismiss)

    is OverspentSheet -> OverspentMenuSheet(month, budget, onAction, onDismiss)

    is ConfirmMonthSheet -> ConfirmMonthDialog(month, request.action, onAction, onDismiss)
  }
}

// The month menu of upstream's budget summary. Checking templates changes nothing, so it isn't
// confirmed
@Composable
internal fun monthActions(
  month: YearMonth,
  templates: Boolean,
  onAction: OnAction<BudgetAction>,
): ImmutableList<MenuItem> =
  MonthAction.entries
    .filter { templates || !it.isTemplates }
    .map { action ->
      MenuItem(
        label = action.label(),
        onClick = {
          if (action == CheckTemplates) {
            onAction(ApplyMonthAction(month, action))
          } else {
            onAction(OpenSheet(SheetRequest.ConfirmMonthSheet(month, action)))
          }
        },
      )
    }
    .toImmutableList()

@Composable
private fun MonthAction.label(): String =
  when (this) {
    CopyLastMonth -> Strings.budgetingCopyLastMonth
    SetZero -> Strings.budgetingMonthZero
    Average3 -> Strings.budgetingMonthAverage3
    Average6 -> Strings.budgetingMonthAverage6
    Average12 -> Strings.budgetingMonthAverage12
    CheckTemplates -> Strings.budgetingTemplatesCheck
    ApplyTemplates -> Strings.budgetingTemplatesApply
    OverwriteTemplates -> Strings.budgetingTemplatesOverwrite
  }

@Composable
private fun ConfirmMonthDialog(
  month: YearMonth,
  action: MonthAction,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  AktualAlertDialog(
    title = action.label(),
    onDismissRequest = onDismiss,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      DialogTextButton(
        kind = Primary,
        text = Strings.commonApply,
        onClick = {
          onDismiss()
          onAction(ApplyMonthAction(month, action))
        },
      )
    },
    content = {
      val name = month.stringLong()
      val text =
        when (action) {
          ApplyTemplates -> Strings.budgetingTemplatesApplyConfirm(name)
          OverwriteTemplates -> Strings.budgetingTemplatesOverwriteConfirm(name)
          CopyLastMonth,
          SetZero,
          Average3,
          Average6,
          Average12,
          CheckTemplates -> Strings.budgetingMonthConfirm(name)
        }
      Text(text)
    },
  )

@Composable
private fun BalanceMenuSheet(
  month: YearMonth,
  budget: MonthBudget,
  category: CategoryRow,
  type: BudgetType,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) {
  val goal = category.goalStatus()
  MenuSheet(
    title = Strings.budgetingEditTitle(category.name, month.stringLong()),
    items = balanceActions(month, category, type, budget.toBudget, onAction),
    onDismiss = onDismiss,
    header = {
      if (goal != null) {
        GoalSection(
          modifier = Modifier.padding(horizontal = Dimens.Huge).padding(bottom = Dimens.Large),
          status = goal,
        )
      }
    },
  )
}

@Composable
private fun TransferBalanceSheet(
  month: YearMonth,
  budget: MonthBudget,
  category: CategoryRow,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  MoneySheet(
    title = Strings.commonTransferFrom(category.name),
    initial = category.balance,
    optionsLabel = Strings.budgetingTransferTo,
    options = budget.pickOptions(toBudgetIf = { true }) { it.id != category.id },
    confirmText = Strings.budgetingTransferConfirm,
    onDismiss = onDismiss,
    onConfirm = { input, to -> onAction(TransferBudget(month, input, category.id, to?.id)) },
  )

@Composable
private fun CoverBalanceSheet(
  month: YearMonth,
  budget: MonthBudget,
  category: CategoryRow,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  MoneySheet(
    title = Strings.budgetingCoverTitle(category.name),
    initial = -category.balance,
    optionsLabel = Strings.budgetingCoverFrom,
    options =
      budget.pickOptions(toBudgetIf = { it > Zero }) { it.id != category.id && it.balance > Zero },
    confirmText = Strings.budgetingCoverConfirm,
    onDismiss = onDismiss,
    onConfirm = { input, from -> onAction(CoverOverspending(month, category.id, from?.id, input)) },
  )

@Composable
private fun HoldBudgetSheet(
  month: YearMonth,
  summary: BudgetSummary.Envelope,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  MoneySheet(
    title = Strings.budgetingHold,
    initial = summary.toBudget,
    optionsLabel = null,
    options = null,
    confirmText = Strings.budgetingHoldConfirm,
    onDismiss = onDismiss,
    onConfirm = { input, _ -> onAction(HoldBudget(month, input)) },
  )

@Composable
private fun TransferAvailableBudgetSheet(
  month: YearMonth,
  budget: MonthBudget,
  summary: BudgetSummary.Envelope,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  MoneySheet(
    title = Strings.budgetingTransferAvailable,
    initial = summary.toBudget,
    optionsLabel = Strings.budgetingTransferTo,
    options = budget.pickOptions { true },
    confirmText = Strings.budgetingTransferConfirm,
    onDismiss = onDismiss,
    onConfirm = { input, to ->
      to?.id?.let { category -> onAction(TransferAvailable(month, input, category)) }
    },
  )

@Composable
private fun CoverOverbudgetedBudgetSheet(
  month: YearMonth,
  budget: MonthBudget,
  summary: BudgetSummary.Envelope,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  MoneySheet(
    title = Strings.budgetingCoverOverbudgetedTitle,
    initial = -summary.toBudget,
    optionsLabel = Strings.budgetingCoverFrom,
    options = budget.pickOptions { it.balance > Zero },
    confirmText = Strings.budgetingCoverConfirm,
    onDismiss = onDismiss,
    onConfirm = { input, from ->
      from?.id?.let { category -> onAction(CoverOverbudgeted(month, category, input)) }
    },
  )

@Composable
private fun OverspentMenuSheet(
  month: YearMonth,
  budget: MonthBudget,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) =
  MenuSheet(
    title = Strings.budgetingCoverPick,
    items =
      budget
        .expenseCategories()
        .filter { it.balance < Zero && !it.carryover }
        .map { category ->
          MenuItem(
            label = category.name,
            trailing = category.balance.formattedString(includeSign = true),
            onClick = { onAction(OpenSheet(SheetRequest.CoverSheet(month, category.id))) },
            opensSheet = true,
          )
        }
        .toImmutableList(),
    onDismiss = onDismiss,
  )

// An item that [opensSheet] shows it on top of the menu, rather than closing the menu first
@Immutable
internal value class MenuItem(
  val label: String,
  val onClick: () -> Unit,
  val trailing: String? = null,
  val opensSheet: Boolean = false,
  val icon: ImageVector? = null,
  val isDestructive: Boolean = false,
)

// packages/desktop-client/src/components/budget/envelope/BalanceMenu.tsx and
// tracking/BalanceMenu.tsx. Tracking budgets can only roll overspending over
@Composable
internal fun balanceActions(
  month: YearMonth,
  category: CategoryRow,
  type: BudgetType,
  toBudget: Amount?,
  onAction: OnAction<BudgetAction>,
): ImmutableList<MenuItem> = buildList {
  if (type == Envelope && category.balance > Zero) {
    +MenuItem(
      label = Strings.budgetingBalanceTransfer,
      onClick = { onAction(OpenSheet(SheetRequest.TransferSheet(month, category.id))) },
      opensSheet = true,
    )
  }
  if (type == Envelope && category.balance < Zero) {
    +MenuItem(
      label = Strings.budgetingBalanceCover,
      onClick = { onAction(OpenSheet(SheetRequest.CoverSheet(month, category.id))) },
      opensSheet = true,
    )
  }
  val fundable = category.goalStatus()?.fundableFrom(toBudget) ?: Zero
  if (fundable > Zero) {
    +MenuItem(
      label = Strings.budgetingGoalFund,
      trailing = fundable.formattedString(),
      onClick = { onAction(TransferAvailable(month, fundable.toInputText(), category.id)) },
    )
  }
  +MenuItem(
    label =
      if (category.carryover) {
        Strings.budgetingBalanceRolloverOff
      } else {
        Strings.budgetingBalanceRolloverOn
      },
    onClick = { onAction(ToggleCarryover(month, category.id, !category.carryover)) },
  )
}
  .toImmutableList()

@Composable
private fun GroupMenuSheet(
  budget: MonthBudget,
  request: SheetRequest.GroupSheet,
  actions: ImmutableList<QuickAction>,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
) {
  val group = budget.group(request.group) ?: return
  MenuSheet(
    title = group.name,
    items =
      when (request.menu) {
        Options -> groupActions(group, isIncome = group.id == budget.income?.id, onAction)
        Budget -> groupBudgetActions(request.month, group.id, actions, onAction)
      },
    onDismiss = onDismiss,
  )
}

private fun MonthBudget.group(id: CategoryGroupId): GroupRow? =
  (groups + listOfNotNull(income)).firstOrNull { it.id == id }

// packages/desktop-client/src/hooks/useGroupBudgetActions.ts (actualbudget/actual#9492): the
// per-category quick actions, applied to the whole group
@Composable
internal fun groupBudgetActions(
  month: YearMonth,
  group: CategoryGroupId,
  actions: ImmutableList<QuickAction>,
  onAction: OnAction<BudgetAction>,
): ImmutableList<MenuItem> =
  actions
    .map { action ->
      MenuItem(
        label = action.string(isGroup = true),
        onClick = { onAction(ApplyGroupQuickAction(month, group, action)) },
      )
    }
    .toImmutableList()

// packages/desktop-client/src/components/modals/CategoryGroupMenuModal.tsx. The income group can
// only be renamed, as upstream
@Composable
internal fun groupActions(
  group: GroupRow,
  isIncome: Boolean,
  onAction: OnAction<BudgetAction>,
): ImmutableList<MenuItem> = buildList {
  +MenuItem(
    label = Strings.commonRenameGroup,
    icon = AktualIcons.Pencil1,
    onClick = { onAction(RenameGroup(group.id, group.name)) },
  )
  if (!isIncome) {
    +MenuItem(
      label = if (group.isHidden) Strings.budgetingGroupUnhide else Strings.budgetingGroupHide,
      icon = if (group.isHidden) AktualIcons.ViewShow else AktualIcons.ViewHide,
      onClick = { onAction(SetGroupHidden(group.id, !group.isHidden)) },
    )
    +MenuItem(
      label = Strings.commonDeleteGroup,
      icon = AktualIcons.Trash,
      isDestructive = true,
      onClick = { onAction(DeleteGroup(group.id, group.name)) },
    )
  }
}
  .toImmutableList()

@Composable
private fun MenuSheet(
  title: String,
  items: ImmutableList<MenuItem>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  header: @Composable () -> Unit = {},
) {
  HostedSheet(onDismiss = onDismiss) {
    Text(
      modifier = modifier.padding(horizontal = Dimens.Huge).padding(bottom = Dimens.Large),
      text = title,
      style = typography.headlineSmall,
    )
    Column(modifier = Modifier.verticalScrollWithBar()) {
      header()
      for (item in items) {
        val color = if (item.isDestructive) colors.errorText else Unspecified
        BottomSheetListItem(
          label = item.label,
          labelColor = color,
          onClick = { if (item.opensSheet) item.onClick() else dismiss(item.onClick) },
          leadingContent =
            item.icon?.let { icon ->
              {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = color.takeOrElse { LocalContentColor.current },
                )
              }
            },
          trailingContent = item.trailing?.let { trailing -> { AmountLabel(trailing) } },
        )
      }
    }
  }
}

// A category to move money to or from, or To Budget when it has no id
@Immutable
internal value class PickOption(val id: CategoryId?, val name: String, val balance: Amount)

// To Budget is listed first when [toBudgetIf] accepts what's left to budget
@Composable
private fun MonthBudget.pickOptions(
  toBudgetIf: ((Amount) -> Boolean)? = null,
  filter: (CategoryRow) -> Boolean,
): ImmutableList<PickOption> = buildList {
  val available = toBudget
  if (available != null && toBudgetIf?.invoke(available) == true) {
    +PickOption(id = null, name = Strings.commonToBudget, balance = available)
  }
  expenseCategories().filter(filter).forEach { +PickOption(it.id, it.name, it.balance) }
}
  .toImmutableList()

// Tracking budgets have nothing left to budget
internal val MonthBudget.toBudget: Amount?
  get() = (summary as? Envelope)?.toBudget

private fun MonthBudget.expenseCategories(): List<CategoryRow> = groups.flatMap { it.categories }

/**
 * An amount, defaulting to [initial] when that's positive, with an optional list to pick where the
 * money comes from or goes to. Confirming needs a positive amount, and a pick when there's a list.
 */
@Composable
private fun MoneySheet(
  title: String,
  initial: Amount,
  optionsLabel: String?,
  options: ImmutableList<PickOption>?,
  confirmText: String,
  onDismiss: () -> Unit,
  onConfirm: (input: String, option: PickOption?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val initialText = if (initial > Zero) initial.toInputText() else ""
  val input =
    rememberTextFieldState(
      initialText = initialText,
      initialSelection = TextRange(0, initialText.length),
    )
  var picked by remember { mutableStateOf(options?.firstOrNull()) }
  val amount = evaluateKeypadInput(input.text.toString())
  val canConfirm = amount != null && amount > Zero && (options == null || picked != null)

  EditorSheet(
    modifier = modifier,
    title = title,
    cancelText = Strings.commonCancel,
    confirmText = confirmText,
    canConfirm = canConfirm,
    onDismiss = onDismiss,
    onConfirm = { onConfirm(input.text.toString(), picked) },
  ) {
    AmountField(modifier = Modifier.fillMaxWidth(), state = input, keypad = true)

    if (options != null) {
      if (optionsLabel != null) Text(text = optionsLabel, style = typography.labelLarge)
      Column {
        for (option in options) {
          BottomSheetListItem(
            label = option.name,
            isSelected = option == picked,
            onClick = { picked = option },
            trailingContent = {
              AmountLabel(option.balance.formattedString(includeSign = true))
            },
          )
        }
      }
    }
  }
}

// packages/desktop-client/src/components/budget/envelope/budgetsummary/ToBudgetMenu.tsx and
// TotalsList.tsx, and tracking/budgetsummary for tracking budgets, which have no actions
@Composable
private fun SummarySheet(
  month: YearMonth,
  summary: BudgetSummary,
  onAction: OnAction<BudgetAction>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  HostedSheet(onDismiss = onDismiss) {
    Column(
      modifier = modifier.padding(horizontal = Dimens.Huge).padding(bottom = Dimens.Large),
      verticalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      Text(text = month.stringLong(), style = typography.headlineSmall)
      for ([label, amount] in summary.rows()) SummaryRow(label, amount)
      HorizontalDivider()
      val headline = summary.headline()
      SummaryRow(headline.label, headline.amount, bold = true)
    }

    if (summary is Envelope) {
      val actions = buildList {
        if (summary.toBudget > Zero) {
          add(Strings.budgetingHold to SheetRequest.HoldSheet(month))
          add(Strings.budgetingTransferAvailable to SheetRequest.TransferAvailableSheet(month))
        }
        if (summary.toBudget < Zero) {
          add(Strings.budgetingCoverOverbudgeted to SheetRequest.CoverOverbudgetedSheet(month))
        }
      }
      for ([label, sheet] in actions) {
        BottomSheetListItem(
          label = label,
          onClick = { onAction(OpenSheet(sheet)) },
        )
      }
      if (summary.held != Zero) {
        BottomSheetListItem(
          label = Strings.budgetingHoldReset,
          onClick = { dismiss { onAction(ResetHold(month)) } },
        )
      }
    }
  }
}

@Composable
private fun BudgetSummary.rows(): List<Pair<String, Amount>> =
  when (this) {
    is Envelope ->
      listOf(
        Strings.commonAvailableFunds to available,
        Strings.budgetingSummaryOverspent to overspentLastMonth,
        Strings.commonBudgeted to -budgeted,
        Strings.budgetingSummaryHeld to -held,
      )

    is Tracking ->
      listOf(
        Strings.budgetingSummaryIncomeBudgeted to incomeBudgeted,
        Strings.budgetingSummaryIncomeReceived to received,
        Strings.budgetingSummaryExpensesBudgeted to budgeted,
        Strings.budgetingSummaryExpensesSpent to spent,
      )
  }

@Composable
internal fun SummaryRow(label: String, amount: Amount, bold: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(text = label, fontSize = textSizes.medium, color = colors.textTertiary)
    Text(
      text = amount.formattedText(includeSign = true),
      fontSize = textSizes.medium,
      fontWeight = if (bold) SemiBold else Normal,
      style = TabularFigures,
    )
  }
}

@Composable
private fun AmountLabel(text: String) =
  Text(
    text = text.redacted(),
    fontSize = textSizes.smallPlus,
    style = TabularFigures,
    color = colors.textTertiary,
  )

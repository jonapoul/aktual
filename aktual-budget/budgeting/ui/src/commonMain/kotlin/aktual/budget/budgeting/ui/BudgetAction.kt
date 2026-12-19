package aktual.budget.budgeting.ui

import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import androidx.compose.runtime.Immutable
import kotlinx.datetime.YearMonth

@Immutable internal sealed interface BudgetAction

internal value object Retry : BudgetAction

internal value class ShowMonth(val month: YearMonth) : BudgetAction

internal value object PreviousMonth : BudgetAction

internal value object NextMonth : BudgetAction

internal value object ShowToday : BudgetAction

internal value class SetMonthCount(val count: Int) : BudgetAction

internal value class SetFittingMonths(val count: Int) : BudgetAction

internal value object ToggleSpent : BudgetAction

internal value object ToggleHidden : BudgetAction

internal value class ToggleGroup(val id: CategoryGroupId) : BudgetAction

internal value object ReviewUncategorised : BudgetAction

internal value object ReorderCategories : BudgetAction

internal value class OpenCategory(val month: YearMonth, val category: CategoryId) : BudgetAction

// Handled by CategoryEditViewModel
internal sealed interface CategoryEdit : BudgetAction

internal value object AddCategory : CategoryEdit

internal value class RenameGroup(val id: CategoryGroupId, val name: String) : CategoryEdit

internal value class SetGroupHidden(val id: CategoryGroupId, val hidden: Boolean) : CategoryEdit

internal value class DeleteGroup(val id: CategoryGroupId, val name: String) : CategoryEdit

// Handled by the scaffold, which shows the sheet
internal value class OpenSheet(val sheet: SheetRequest) : BudgetAction

// Changes the budget's amounts
internal sealed interface BudgetWrite : BudgetAction

internal value class SetBudget(val month: YearMonth, val category: CategoryId, val input: String) :
  BudgetWrite

internal data class ApplyQuickAction(
  val month: YearMonth,
  val category: CategoryId,
  val action: QuickAction,
) : BudgetWrite

// For every visible category in the group
internal data class ApplyGroupQuickAction(
  val month: YearMonth,
  val group: CategoryGroupId,
  val action: QuickAction,
) : BudgetWrite

// Typed amounts are unsigned. A null category is To Budget
internal value class TransferBudget(
  val month: YearMonth,
  val input: String,
  val from: CategoryId,
  val to: CategoryId?,
) : BudgetWrite

internal value class CoverOverspending(
  val month: YearMonth,
  val to: CategoryId,
  val from: CategoryId?,
  val input: String,
) : BudgetWrite

internal value class ToggleCarryover(
  val month: YearMonth,
  val category: CategoryId,
  val enabled: Boolean,
) : BudgetWrite

internal value class HoldBudget(val month: YearMonth, val input: String) : BudgetWrite

internal value class ResetHold(val month: YearMonth) : BudgetWrite

internal value class TransferAvailable(
  val month: YearMonth,
  val input: String,
  val category: CategoryId,
) : BudgetWrite

internal value class CoverOverbudgeted(
  val month: YearMonth,
  val category: CategoryId,
  val input: String,
) : BudgetWrite

// Every category in the month, once confirmed
internal value class ApplyMonthAction(val month: YearMonth, val action: MonthAction) : BudgetWrite

// packages/desktop-client/src/components/budget/envelope/budgetsummary/BudgetMonthMenu.tsx. The
// template entries only show while goal templates are on
internal enum class MonthAction {
  CopyLastMonth,
  SetZero,
  Average3,
  Average6,
  Average12,
  CheckTemplates,
  ApplyTemplates,
  OverwriteTemplates;

  val isTemplates: Boolean
    get() = this == CheckTemplates || this == ApplyTemplates || this == OverwriteTemplates
}

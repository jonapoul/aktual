package aktual.budget.budgeting.vm

import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.Goal
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.YearMonth

@Immutable
sealed interface BudgetCategoryState {
  value object Loading : BudgetCategoryState

  // Deleted, or the budget failed to load
  value object Failed : BudgetCategoryState

  data class Loaded(
    val type: BudgetType,
    val name: String,
    val group: String,
    val isIncome: Boolean,
    val isHidden: Boolean,
    // Its categories read as hidden too, and only the group can be unhidden, as upstream
    val isGroupHidden: Boolean,
    val selected: YearMonth,
    val current: YearMonth,
    // Oldest first, up to twelve months ending at the month the screen opened on
    val history: ImmutableList<CategoryHistoryMonth>,
  ) : BudgetCategoryState {
    val selectedMonth: CategoryHistoryMonth?
      get() = history.firstOrNull { it.month == selected }
  }
}

// Amounts keep their transaction sign, so spending is negative
@Immutable
value class CategoryHistoryMonth(
  val month: YearMonth,
  val budgeted: Amount,
  val spent: Amount,
  val balance: Amount,
  val carryover: Boolean,
  val goal: Goal? = null,
)

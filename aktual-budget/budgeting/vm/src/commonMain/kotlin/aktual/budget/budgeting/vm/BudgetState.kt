package aktual.budget.budgeting.vm

import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Goal
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus

@Immutable
sealed interface BudgetState {
  value object Loading : BudgetState

  value object Failed : BudgetState

  data class Loaded(
    val type: BudgetType,
    // The first visible month
    val month: YearMonth,
    val current: YearMonth,
    val earliest: YearMonth,
    val latest: YearMonth,
    // How many months are visible, and the most that fit
    val monthCount: Int,
    val maxMonthCount: Int,
    // The visible months and their neighbours. One that hasn't loaded yet is missing
    val months: ImmutableList<MonthBudget>,
    val showSpent: Boolean,
    val showHidden: Boolean,
    // Whether the goal templates feature is on
    val templatesEnabled: Boolean = false,
  ) : BudgetState {
    val lastMonth: YearMonth
      get() = month.plus(monthCount - 1, MONTH)

    val canGoBack: Boolean
      get() = month > earliest

    val canGoForward: Boolean
      get() = lastMonth < latest

    val isEmpty: Boolean
      get() = months.firstOrNull()?.isEmpty == true

    operator fun get(month: YearMonth): MonthBudget? = months.firstOrNull { it.month == month }
  }
}

// Amounts keep their transaction sign, so spending is negative
@Immutable
data class MonthBudget(
  val month: YearMonth,
  val summary: BudgetSummary,
  val groups: ImmutableList<GroupRow>,
  // Upstream only shows the first income group
  val income: GroupRow?,
  val banners: ImmutableList<Banner>,
) {
  val isEmpty: Boolean
    get() = groups.isEmpty() && income == null
}

fun MonthBudget.category(id: CategoryId): CategoryRow? =
  (groups + listOfNotNull(income)).firstNotNullOfOrNull { group ->
    group.categories.firstOrNull { it.id == id }
  }

@Immutable
sealed interface BudgetSummary {
  // packages/desktop-client/src/components/budget/envelope/budgetsummary/TotalsList.tsx.
  // Overspending carried from last month is negative, and held is what's kept back for next month
  data class Envelope(
    val toBudget: Amount,
    val available: Amount,
    val budgeted: Amount,
    val overspentLastMonth: Amount = Zero,
    val held: Amount = Zero,
  ) : BudgetSummary

  // packages/desktop-client/src/components/mobile/budget/BudgetTable.tsx Saved. Months that
  // haven't finished show what the budget is set to save, others what was actually saved
  value class Tracking(
    val saved: Amount,
    val isProjected: Boolean,
    val budgeted: Amount,
    val spent: Amount,
    val incomeBudgeted: Amount = Zero,
    val received: Amount = Zero,
  ) : BudgetSummary
}

@Immutable
data class GroupRow(
  val id: CategoryGroupId,
  val name: String,
  val isHidden: Boolean,
  val isCollapsed: Boolean,
  val budgeted: Amount,
  val spent: Amount,
  val balance: Amount,
  val categories: ImmutableList<CategoryRow>,
)

@Immutable
data class CategoryRow(
  val id: CategoryId,
  val name: String,
  // Also set when its group is hidden
  val isHidden: Boolean,
  val budgeted: Amount,
  val spent: Amount,
  val balance: Amount,
  val carryover: Boolean,
  val goal: Goal? = null,
)

// packages/desktop-client/src/components/mobile/budget/BudgetPage.tsx Banners
@Immutable
sealed interface Banner {
  value class Uncategorised(val count: Int) : Banner

  value class Overspent(val count: Int, val total: Amount) : Banner

  value class Overbudgeted(val amount: Amount) : Banner
}

package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.Banner
import aktual.budget.budgeting.vm.BudgetState
import aktual.budget.budgeting.vm.BudgetSummary
import aktual.budget.budgeting.vm.CategoryRow
import aktual.budget.budgeting.vm.GroupRow
import aktual.budget.budgeting.vm.MonthBudget
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Goal
import aktual.budget.model.sumOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus

internal fun category(
  name: String,
  budgeted: Double,
  spent: Double,
  balance: Double,
  carryover: Boolean = false,
  isHidden: Boolean = false,
  goal: Goal? = null,
) =
  CategoryRow(
    id = CategoryId(name),
    name = name,
    isHidden = isHidden,
    budgeted = Amount(budgeted),
    spent = Amount(spent),
    balance = Amount(balance),
    carryover = carryover,
    goal = goal,
  )

internal fun group(
  name: String,
  vararg categories: CategoryRow,
  isCollapsed: Boolean = false,
  isHidden: Boolean = false,
) =
  GroupRow(
    id = CategoryGroupId(name),
    name = name,
    isHidden = isHidden,
    isCollapsed = isCollapsed,
    budgeted = categories.sumOf { it.budgeted },
    spent = categories.sumOf { it.spent },
    balance = categories.sumOf { it.balance },
    categories = categories.toList().toImmutableList(),
  )

private val PREVIEW_GROUPS =
  persistentListOf(
    group(
      "Bills",
      category("Rent", budgeted = 900.0, spent = -900.0, balance = 0.0),
      category("Utilities", budgeted = 100.0, spent = -60.0, balance = 40.0),
      category("Phone", budgeted = 50.0, spent = -50.0, balance = 0.0),
    ),
    group(
      "Food",
      category("Groceries", budgeted = 350.0, spent = -325.0, balance = 25.0),
      category("Eating out", budgeted = 100.0, spent = -140.0, balance = -40.0),
      category("Takeaway", budgeted = 0.0, spent = 0.0, balance = 0.0, isHidden = true),
    ),
    group(
      "Transport",
      category("Fuel", budgeted = 120.0, spent = -108.0, balance = 12.0),
      category("Parking", budgeted = 40.0, spent = -20.0, balance = 20.0, carryover = true),
    ),
    group(
      "Savings",
      category("Emergency fund", budgeted = 300.0, spent = 0.0, balance = 900.0, carryover = true),
      isCollapsed = true,
    ),
  )

private val PREVIEW_INCOME =
  group(
    "Income",
    category("Salary", budgeted = 2_500.0, spent = 2_500.0, balance = 0.0),
    category("Side work", budgeted = 200.0, spent = 180.0, balance = 0.0),
  )

private val PREVIEW_MONTH =
  MonthBudget(
    month = YearMonth(2026, 10),
    summary =
      BudgetSummary.Envelope(
        toBudget = Amount(620.0),
        available = Amount(2_680.0),
        budgeted = Amount(2_060.0),
      ),
    groups = PREVIEW_GROUPS,
    income = PREVIEW_INCOME,
    banners =
      persistentListOf(
        Banner.Uncategorised(count = 3),
        Banner.Overspent(count = 1, total = Amount(-40.0)),
      ),
  )

private val PREVIEW_TRACKING_MONTH =
  PREVIEW_MONTH.copy(
    summary =
      BudgetSummary.Tracking(
        saved = Amount(640.0),
        isProjected = true,
        budgeted = Amount(2_060.0),
        spent = Amount(-1_603.0),
      ),
    banners = persistentListOf(),
  )

internal val PREVIEW_ENVELOPE =
  BudgetState.Loaded(
    type = Envelope,
    month = YearMonth(2026, 10),
    current = YearMonth(2026, 10),
    earliest = YearMonth(2026, 1),
    latest = YearMonth(2027, 10),
    monthCount = 1,
    maxMonthCount = 1,
    months = persistentListOf(PREVIEW_MONTH),
    showSpent = false,
    showHidden = true,
  )

internal val PREVIEW_LATER = PREVIEW_ENVELOPE.copy(month = YearMonth(2027, 3))

internal val PREVIEW_TRACKING =
  PREVIEW_ENVELOPE.copy(
    type = Tracking,
    months = persistentListOf(PREVIEW_TRACKING_MONTH),
    showSpent = true,
    showHidden = false,
  )

internal val PREVIEW_EMPTY =
  PREVIEW_ENVELOPE.copy(
    months =
      persistentListOf(
        PREVIEW_MONTH.copy(
          groups = persistentListOf(),
          income = null,
          banners = persistentListOf(),
        ),
      ),
  )

// Starts a month back, so the current month isn't the first column
internal fun previewColumns(count: Int, type: BudgetType = Envelope): BudgetState.Loaded {
  val template = if (type == Envelope) PREVIEW_MONTH else PREVIEW_TRACKING_MONTH
  val first = YearMonth(2026, 9)
  return PREVIEW_ENVELOPE.copy(
    type = type,
    month = first,
    monthCount = count,
    maxMonthCount = 4,
    months = List(count) { template.copy(month = first.plus(it, MONTH)) }.toImmutableList(),
  )
}

private val PREVIEW_GOALS =
  mapOf(
    "Rent" to Goal(Amount(900.0), isLongTerm = false),
    "Utilities" to Goal(Amount(150.0), isLongTerm = false),
    "Groceries" to Goal(Amount(300.0), isLongTerm = false),
    "Eating out" to Goal(Amount(100.0), isLongTerm = false),
    "Parking" to Goal(Amount(200.0), isLongTerm = true),
    "Side work" to Goal(Amount(300.0), isLongTerm = true),
  )

internal fun BudgetState.Loaded.withPreviewGoals(): BudgetState.Loaded =
  copy(months = months.map { it.withPreviewGoals(type) }.toImmutableList())

// Envelope budgets ignore goals on income
private fun MonthBudget.withPreviewGoals(type: BudgetType) =
  copy(
    groups = groups.map { it.withPreviewGoals() }.toImmutableList(),
    income = if (type == Tracking) income?.withPreviewGoals() else income,
  )

private fun GroupRow.withPreviewGoals() =
  copy(categories = categories.map { it.copy(goal = PREVIEW_GOALS[it.name]) }.toImmutableList())

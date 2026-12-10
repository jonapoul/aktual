package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.Banner
import aktual.budget.budgeting.vm.BudgetCategoryState
import aktual.budget.budgeting.vm.BudgetState
import aktual.budget.budgeting.vm.BudgetSummary
import aktual.budget.budgeting.vm.CategoryDialog
import aktual.budget.budgeting.vm.CategoryHistoryMonth
import aktual.budget.budgeting.vm.GroupChoice
import aktual.budget.budgeting.vm.MonthBudget
import aktual.budget.model.Amount
import aktual.budget.model.CategoryGroupId
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Categories
import aktual.test.readme.Demo.Groups
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import aktual.theme.MidnightColors
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DateTimeUnit.Companion.MONTH
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus

class ReadmeScreenshots {
  @Test
  fun budget() =
    readmeScreenshot("feature_budget", budgetName = Demo.BUDGET_NAME, colors = MidnightColors) {
      BudgetScaffold(state = STATE, onAction = {}, isCompact = true)
    }

  @Test
  fun budgetSheet() =
    readmeScreenshot("feature_budget_sheet", budgetName = Demo.BUDGET_NAME, colors = DarkColors) {
      BudgetCategoryScaffold(
        state = CATEGORY,
        onBack = {},
        onSelect = {},
        onViewTransactions = {},
        onHide = {},
        onRename = {},
        onDelete = {},
      )
    }

  @Test
  fun budgetCreate() =
    readmeScreenshot(
      "feature_budget_create",
      budgetName = Demo.BUDGET_NAME,
      colors = MidnightColors,
      interact = { onNode(hasSetTextAction()).performTextInput("Car") },
    ) {
      BudgetScaffold(state = STATE, onAction = {}, isCompact = true)
      CategoryEditDialog(dialog = ADD_DIALOG, onAction = {})
    }

  private companion object {
    val CURRENT = YearMonth(Demo.Today.year, Demo.Today.month)

    // Oldest first, ending at the current month
    val HISTORY =
      listOf(
          90.0 to -64.12,
          90.0 to -97.40,
          90.0 to -71.88,
          90.0 to -142.35,
          100.0 to -83.21,
          100.0 to -118.64,
          100.0 to -76.09,
          100.0 to -104.77,
          110.0 to -88.30,
          110.0 to -95.42,
          110.0 to -79.56,
          120.0 to -58.82,
        )
        .mapIndexed { index, (budgeted, spent) ->
          CategoryHistoryMonth(
            month = CURRENT.minus(11 - index, MONTH),
            budgeted = Amount(budgeted),
            spent = Amount(spent),
            balance = Amount(budgeted + spent),
            carryover = false,
          )
        }
        .toImmutableList()

    val CATEGORY =
      BudgetCategoryState.Loaded(
        type = Envelope,
        name = Categories.FOOD,
        group = Groups.USUAL_EXPENSES,
        isIncome = false,
        isHidden = false,
        isGroupHidden = false,
        selected = CURRENT,
        current = CURRENT,
        history = HISTORY,
      )

    val ADD_DIALOG =
      CategoryDialog.Add(
        groups =
          persistentListOf(
            GroupChoice(CategoryGroupId(Groups.BILLS), Groups.BILLS, isIncome = false),
            GroupChoice(
              CategoryGroupId(Groups.USUAL_EXPENSES),
              Groups.USUAL_EXPENSES,
              isIncome = false,
            ),
            GroupChoice(CategoryGroupId(Groups.INCOME), Groups.INCOME, isIncome = true),
          ),
      )

    fun row(name: String, budgeted: Double, balance: Double) =
      category(name, budgeted = budgeted, spent = balance - budgeted, balance = balance)

    val STATE =
      BudgetState.Loaded(
        type = Envelope,
        month = CURRENT,
        current = CURRENT,
        earliest = YearMonth(2026, 1),
        latest = YearMonth(2027, 10),
        monthCount = 1,
        maxMonthCount = 1,
        months =
          persistentListOf(
            MonthBudget(
              month = CURRENT,
              summary =
                BudgetSummary.Envelope(
                  toBudget = Amount(330.68),
                  available = Amount(6_471.57),
                  budgeted = Amount(3_030.0),
                ),
              groups =
                persistentListOf(
                  group(
                    Groups.USUAL_EXPENSES,
                    row(Categories.FOOD, budgeted = 400.0, balance = 435.37),
                    row(Categories.RESTAURANTS, budgeted = 300.0, balance = 127.29),
                    row(Categories.ENTERTAINMENT, budgeted = 100.0, balance = -182.56),
                    row(Categories.CLOTHING, budgeted = 30.0, balance = -145.99),
                    row(Categories.GENERAL, budgeted = 500.0, balance = 145.06),
                    row(Categories.GIFT, budgeted = 75.0, balance = -193.90),
                    row(Categories.MEDICAL, budgeted = 100.0, balance = -607.36),
                    row(Categories.SAVINGS, budgeted = 0.0, balance = 0.0),
                  ),
                  group(
                    Groups.BILLS,
                    row(Categories.POWER, budgeted = 100.0, balance = 12.40),
                    row(Categories.WATER, budgeted = 50.0, balance = 8.15),
                    row(Categories.MORTGAGE, budgeted = 1_200.0, balance = 0.0),
                    row(Categories.INTERNET, budgeted = 100.0, balance = 0.0),
                    row(Categories.CELL, budgeted = 75.0, balance = 4.88),
                  ),
                ),
              income =
                group(
                  Groups.INCOME,
                  row(Categories.INCOME, budgeted = 0.0, balance = 0.0),
                  row(Categories.MISC, budgeted = 0.0, balance = 0.0),
                ),
              banners =
                persistentListOf(Banner.Overspent(count = 4, total = Amount(-1_129.81))),
            ),
          ),
        showSpent = false,
        showHidden = true,
      )
  }
}

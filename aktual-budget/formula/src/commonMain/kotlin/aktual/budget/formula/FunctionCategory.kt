package aktual.budget.formula

import aktual.core.utils.Calendar
import kotlinx.datetime.YearMonth

enum class FunctionCategory {
  BudgetData,
  Logic,
  Maths,
  Words,
  Dates,
  Finance,
  Lookup,
  Info,
}

// Every function formulas can call, by category and sorted by name
fun functionNames(): Map<FunctionCategory, List<String>> =
  functionsByCategory(
      calendar = { error("Only the names are used") },
      data = NoData,
      format = FormulaFormat(),
    )
    .mapValues { [_, functions] -> functions.keys.sorted() }

// Everything [FormulaEvaluator] can call, so [functionNames] can't miss any
internal fun functionsByCategory(
  calendar: Calendar,
  data: FormulaDataSource,
  format: FormulaFormat,
): Map<FunctionCategory, Map<String, FormulaFunction>> =
  FunctionCategory.entries.associateWith { category ->
    when (category) {
      BudgetData -> queryFunctions(data, calendar)
      Logic -> LOGICAL_FUNCTIONS
      Maths -> MATH_FUNCTIONS + CONDITIONAL_FUNCTIONS
      Words -> TEXT_FUNCTIONS + REGEX_FUNCTIONS + formatFunctions(format)
      Dates -> dateFunctions(calendar)
      Finance -> FINANCIAL_FUNCTIONS
      Lookup -> LOOKUP_FUNCTIONS
      Info -> INFO_FUNCTIONS
    }
  }

private object NoData : FormulaDataSource {
  override suspend fun querySum(name: String) = null

  override suspend fun queryCount(name: String) = null

  override suspend fun queryCategories(name: String) = null

  override suspend fun queryMonths(name: String) = null

  override suspend fun accountBalance(account: String) = null

  override suspend fun budgetMonth(month: YearMonth) = emptyMap<String, CategoryBudget>()
}

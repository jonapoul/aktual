package aktual.budget.budgeting.domain

import aktual.budget.model.CategoryId
import kotlinx.datetime.YearMonth

// What templates read from the budget to work out one month
internal interface TemplateData {
  val month: BudgetMonth
  val currentMonth: YearMonth
  val hideFraction: Boolean
  val schedules: ScheduleData

  // Null before the budget starts
  suspend fun month(month: YearMonth): BudgetMonth?

  // Averages are in cents with their transaction sign, so spending is negative
  suspend fun monthlyAverage(category: CategoryId, months: Int): Double

  suspend fun weeklyAverage(category: CategoryId, weeks: Int): Double
}

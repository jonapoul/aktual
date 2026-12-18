package aktual.budget.budgeting.domain

import aktual.budget.db.dao.BudgetDao
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryId
import aktual.core.utils.Calendar
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.yearMonth

// Spending averages from packages/loot-core/src/server/budget/actions.ts, with the transactions'
// sign
internal class CategoryAverages(private val budgetDao: BudgetDao, private val calendar: Calendar) {
  // getAverageMonths(). Newest first, from the month before but never later than last month
  fun window(month: YearMonth, count: Int): List<YearMonth> {
    val first = minOf(month.minus(1, MONTH), calendar.today().yearMonth.minus(1, MONTH))
    return generateSequence(first) { it.minus(1, MONTH) }.take(count).toList()
  }

  // Every category's spending across the window, fetched once for all of them
  suspend fun spentIn(window: List<YearMonth>): Map<MonthCategory, Long> =
    if (window.isEmpty()) {
      emptyMap()
    } else {
      budgetDao.spentByMonth(window.last().firstDay, window.first().lastDay).associate {
        MonthCategory(it.month.toYearMonth(), it.category) to it.total
      }
    }

  // getCategoryAverage()
  suspend fun monthly(
    type: BudgetType,
    window: List<YearMonth>,
    spent: Map<MonthCategory, Long>,
    category: CategoryId,
  ): Long {
    if (window.isEmpty()) return 0
    // getAverageMonths() stops before the category's first activity
    val firstActivity = budgetDao.firstActivityMonth(type, category, window.first())
    val months = window.takeWhile { firstActivity == null || it >= firstActivity }
    if (months.isEmpty()) return 0
    val sum = months.sumOf { spent[MonthCategory(it, category)] ?: 0L }
    // Math.round() rounds halves up
    return floor(sum.toDouble() / months.size + HALF).toLong()
  }

  // getCategoryWeeklyAverage() and weekly-average.ts. The whole weeks before the month, or before
  // today if it hasn't started, leaving out weeks before the category's first transaction
  suspend fun weekly(month: YearMonth, weeks: Int, category: CategoryId): Double {
    val end = minOf(month.firstDay, calendar.today()).minus(1, DAY)
    val first = budgetDao.firstTransactionDate(category, end) ?: return 0.0
    val count = minOf(weeks, ceil((first.daysUntil(end) + 1).toDouble() / DAYS_IN_WEEK).toInt())
    if (count <= 0) return 0.0
    val start = end.minus(count * DAYS_IN_WEEK - 1, DAY)
    return budgetDao.spentBetween(category, start, end).toDouble() / count
  }

  private companion object {
    const val HALF = 0.5
    const val DAYS_IN_WEEK = 7
  }
}

package aktual.budget.budgeting.domain

import aktual.budget.model.Amount
import aktual.budget.model.Template
import aktual.budget.model.Template.Limit
import kotlin.math.roundToLong
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

private const val DAYS_IN_WEEK = 7
private const val MONTHS_IN_YEAR = 12

internal fun Double.toCents(): Long = Amount(this).toLong()

internal val Template.Percentage.isAllIncome: Boolean
  get() = category.equals("all income", ignoreCase = true)

internal val Template.Percentage.isAvailableFunds: Boolean
  get() = category.equals("available funds", ignoreCase = true)

// Notes use the income category's name, automations use its ID
internal fun Template.Percentage.findSource(categories: List<CategoryMonth>): CategoryMonth? =
  categories.firstOrNull {
    it.isIncome && (it.id.toString() == category || it.name.equals(category, ignoreCase = true))
  }

// Limits on copies are ignored, as upstream
internal fun Template.limit(): Limit? =
  when (this) {
    is Simple -> limit
    is Periodic -> limit
    is Remainder -> limit
    is Cap -> toLimit()
    is Average,
    is By,
    is Copy,
    is Invalid,
    is LongTermGoal,
    is Percentage,
    is Refill,
    is Schedule,
    is Spend,
    is Unknown,
    is WeeklyAverage -> null
  }

internal fun Template.Cap.toLimit() = Limit(amount, hold, period, start)

// Weekly limits count each week that starts in the month
internal fun Limit.centsIn(month: YearMonth): Long {
  val cents = amount.toCents()
  return when (period) {
    Daily -> cents * month.numberOfDays
    Weekly -> cents * (start?.countIn(month, days = DAYS_IN_WEEK.toLong()) ?: 0L)
    Monthly -> cents
  }
}

// How often the amount falls in the month
internal fun Template.Periodic.countIn(month: YearMonth): Long {
  val start = starting ?: month.firstDay
  val interval = period.amount.toLong()
  return when (period.unit) {
    Day -> start.countIn(month, days = interval)
    Week -> start.countIn(month, days = interval * DAYS_IN_WEEK)
    Month -> start.yearMonth.countIn(month, months = interval)
    Year -> start.yearMonth.countIn(month, months = interval * MONTHS_IN_YEAR)
  }
}

private fun LocalDate.countIn(month: YearMonth, days: Long): Long {
  val untilStart = daysUntil(month.firstDay).toLong()
  // Days into the month of the first occurrence
  val first = if (untilStart > 0) (-untilStart).mod(days) else -untilStart
  val last = month.numberOfDays - 1
  return if (first > last) 0 else (last - first) / days + 1
}

private fun YearMonth.countIn(month: YearMonth, months: Long): Long {
  val elapsed = monthsUntil(month)
  return if (elapsed >= 0 && elapsed % months == 0L) 1 else 0
}

// Always 4 or 5
internal fun DayOfWeek.countIn(month: YearMonth): Int {
  val offset = (isoDayNumber - month.firstDay.dayOfWeek.isoDayNumber).mod(DAYS_IN_WEEK)
  return (month.numberOfDays - 1 - offset) / DAYS_IN_WEEK + 1
}

private fun repeatMonths(annual: Boolean?, repeat: Int?): Int? {
  val count = repeat?.takeIf { it > 0 }
  return if (annual == true) (count ?: 1) * MONTHS_IN_YEAR else count
}

// packages/loot-core/src/shared/templates.ts. Repeating targets move on to their next month instead
internal fun Template.isExpired(month: YearMonth): Boolean =
  this is By && this.month < month && repeatMonths(annual, repeat) == null ||
    this is Spend && this.month < month && repeatMonths(annual, repeat) == null

// Moves a repeating target forward until it's no longer in the past
private fun monthsLeft(from: YearMonth, target: YearMonth, repeat: Int?): Int {
  val left = from.monthsUntil(target)
  return if (left < 0 && repeat != null) left.mod(repeat) else left
}

// What to budget this month towards every target, based on the closest one
internal fun List<Template.By>.centsFor(month: YearMonth, carried: Long): Long {
  val targets = map { template ->
    val repeat = repeatMonths(template.annual, template.repeat)
    Target(template.amount.toCents(), monthsLeft(month, template.month, repeat), repeat)
  }
  val shortest = targets.minOfOrNull { it.monthsLeft } ?: 0
  val needed = targets.sumOf { it.neededWithin(shortest) }
  return ((needed - carried).toDouble() / (shortest + 1)).roundToLong().coerceAtLeast(0)
}

private value class Target(val cents: Long, val monthsLeft: Int, val repeat: Int?) {
  fun neededWithin(months: Int): Long =
    when {
      monthsLeft <= months -> cents
      repeat != null -> (cents.toDouble() / repeat * (repeat - monthsLeft + months)).roundToLong()
      else -> (cents.toDouble() / (monthsLeft + 1) * (months + 1)).roundToLong()
    }
}

// Saves up for the target, counting what's been budgeted since the first month even if it's spent
internal suspend fun Template.Spend.centsFor(
  month: YearMonth,
  carried: Long,
  history: suspend (YearMonth) -> CategoryMonth?,
): Long {
  val left = monthsLeft(month, this.month, repeatMonths(annual, repeat))
  if (left < 0) return 0
  val first = from.plus(left - month.monthsUntil(this.month), MONTH)
  var saved = carried
  if (first < month) {
    saved = history(first)?.let { it.balance - it.spent }?.toLong() ?: 0
    var next = first.plus(1, MONTH)
    while (next < month) {
      saved += history(next)?.budgeted?.toLong() ?: 0L
      next = next.plus(1, MONTH)
    }
  }
  return ((amount.toCents() - saved).toDouble() / (left + 1)).roundToLong().coerceAtLeast(0)
}

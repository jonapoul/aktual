package aktual.budget.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

private const val MAX_RECUR_PERIODS = 100_000
private const val DAYS_PER_WEEK = 7
private const val MAX_ADVANCE_ATTEMPTS = 7
// Upstream's WEEKEND_SHIFT_PAD_DAYS, more than moving off a weekend can shift a date
private const val WEEKEND_SHIFT_DAYS = 3
private const val MONTHS_PER_YEAR = 12
private const val SHORTEST_MONTH_END = 29
private const val LONGEST_MONTH_END = 31
private const val FEBRUARY = 2
private val MONTHS_WITHOUT_31 = listOf(2, 4, 6, 9, 11)

// How far past the start to look for occurrences, widening once for sparse configs (e.g. every 10
// years)
private val SEARCH_HORIZON_YEARS = listOf(2, 100)

value class RecurOccurrences(val dates: List<LocalDate>, val exhausted: Boolean)

// packages/loot-core/src/shared/schedules.ts recurConfigToRSchedule(), expanded the way rSchedule
// does: occurrences on or after the start date, and the end date is inclusive. A day of the month
// that a month doesn't have falls on its last day instead, as does a yearly Feb 29 (ported from
// actualbudget/actual#9225). The count covers all of a period's dates together, without
// duplicates.
fun RecurConfig.occurrences(until: LocalDate): RecurOccurrences {
  val interval = (interval ?: 1).coerceAtLeast(1)
  val rule: PeriodRule =
    when (frequency) {
      Daily -> PeriodRule { k -> listOf(start.plus(k * interval, DAY)) }
      Weekly -> PeriodRule { k -> listOf(start.plus(k * interval * DAYS_PER_WEEK, DAY)) }
      Yearly ->
        PeriodRule { k ->
          listOf(clampedDate(YearMonth(start.year + k * interval, start.month), start.day))
        }
      Monthly -> monthlyRule(interval)
      Unknown -> PeriodRule { emptyList() }
    }
  val [dates, exhausted] = expand(rule, until)
  return RecurOccurrences(dates, exhausted)
}

// packages/loot-core/src/shared/schedules.ts hasShortMonthFallback() (actualbudget/actual#9225):
// whether a monthly schedule has a day of the month that some month it falls in doesn't have, so
// lands on that month's last day. A schedule that only has the last day (-1) doesn't count.
fun RecurConfig.usesLastDayOfShortMonths(): Boolean {
  if (frequency != Monthly) return false
  val patterns = patterns.orEmpty()
  val days =
    when {
      patterns.any { it.type == Day } -> patterns.filter { it.type == Day }.map { it.value }
      patterns.isEmpty() && start.day >= SHORTEST_MONTH_END -> listOf(start.day)
      else -> emptyList()
    }
  if (days == listOf(LONGEST_MONTH_END)) return true
  if (days.isEmpty() || -1 in days || days.none { it >= SHORTEST_MONTH_END }) return false

  // Only months the interval ever reaches can need a fallback
  val step = gcd((interval ?: 1).coerceAtLeast(1), MONTHS_PER_YEAR)
  val startMonth = start.month.number
  return days
    .filter { it >= SHORTEST_MONTH_END }
    .flatMap { if (it == LONGEST_MONTH_END) MONTHS_WITHOUT_31 else listOf(FEBRUARY) }
    .any { month -> (month - startMonth).mod(step) == 0 }
}

private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

// The dates of the kth period of a rule, in order
private fun interface PeriodRule {
  fun dates(k: Int): List<LocalDate>
}

private fun RecurConfig.monthlyRule(interval: Int): PeriodRule {
  val startMonth = start.yearMonth
  fun month(k: Int) = startMonth.plus(k * interval, MONTH)

  val patterns = patterns.orEmpty()
  if (patterns.isEmpty()) {
    return PeriodRule { k -> listOf(clampedDate(month(k), start.day)) }
  }

  val days = patterns.filter { it.type == Day }
  val weekdays = patterns.filter { it.type != Day && it.type != Unknown }
  return PeriodRule { k ->
    buildSet {
      days.forEach { addAll(listOfNotNull(dayOfMonth(month(k), it.value))) }
      weekdays.forEach { addAll(nthWeekday(month(k), it)) }
    }
      .sorted()
  }
}

private fun RecurConfig.expand(
  rule: PeriodRule,
  until: LocalDate,
): Pair<List<LocalDate>, Boolean> {
  val count = endOccurrences?.takeIf { endMode == AfterNOccurrences }
  val last = endDate?.takeIf { endMode == OnDate }
  val dates = mutableListOf<LocalDate>()
  for (k in 0 until MAX_RECUR_PERIODS) {
    for (date in rule.dates(k).filter { it >= start }) {
      val exhausted =
        when {
          last != null && date > last -> true
          count != null && dates.size >= count -> true
          date > until -> false
          else -> null
        }
      if (exhausted != null) return dates to exhausted
      dates += date
    }
  }
  return dates to false
}

// A day the month doesn't have falls on its last day
private fun clampedDate(month: YearMonth, day: Int): LocalDate =
  LocalDate(month.year, month.month, day.coerceAtMost(month.numberOfDays))

// Negative values count back from the end of the month, so -1 is the last day
private fun dayOfMonth(month: YearMonth, value: Int): LocalDate? =
  when {
    value in 1..LONGEST_MONTH_END -> clampedDate(month, value)
    value < 0 && -value <= month.numberOfDays ->
      LocalDate(month.year, month.month, month.numberOfDays + value + 1)
    else -> null
  }

// "2nd Monday" or "last Friday" (-1) of the month. Zero means every one of those weekdays.
private fun nthWeekday(month: YearMonth, pattern: RecurPattern): List<LocalDate> {
  val weekday = pattern.type.dayOfWeek() ?: return emptyList()
  val all = (month.firstDay..month.lastDay).filter { it.dayOfWeek == weekday }
  val n = pattern.value
  return when {
    n > 0 -> listOfNotNull(all.getOrNull(n - 1))
    n < 0 -> listOfNotNull(all.getOrNull(all.size + n))
    else -> all
  }
}

private fun RecurType.dayOfWeek(): DayOfWeek? =
  when (this) {
    Sunday -> SUNDAY
    Monday -> MONDAY
    Tuesday -> TUESDAY
    Wednesday -> WEDNESDAY
    Thursday -> THURSDAY
    Friday -> FRIDAY
    Saturday -> SATURDAY
    Day,
    Unknown -> null
  }

// packages/loot-core/src/shared/schedules.ts getDateWithSkippedWeekend()
fun RecurConfig.adjustForWeekend(date: LocalDate): LocalDate {
  val saturday = date.dayOfWeek == SATURDAY
  val sunday = date.dayOfWeek == SUNDAY
  return when {
    skipWeekend != true || !(saturday || sunday) -> date
    weekendSolveMode == Before -> date.minus(if (saturday) 1 else 2, DAY)
    else -> date.plus(if (saturday) 2 else 1, DAY)
  }
}

// packages/loot-core/src/server/schedules/app.ts getNextDateFrom(): the first occurrence on or
// after the day, or the final one when a limited schedule has run out, moved off a weekend if
// configured. An earlier weekend occurrence moved after the weekend onto the day or later comes
// first.
fun RecurConfig.nextDate(from: LocalDate): LocalDate? {
  val next = firstDateFrom(from)
  val movedOntoDay = movedAfterWeekendOnto(from)
  return if (movedOntoDay != null && (next == null || movedOntoDay < next)) movedOntoDay else next
}

// packages/loot-core/src/shared/schedules.ts getNextDateAfter(): the next date later than [after],
// moved off a weekend if configured, or null once a limited schedule has run out
fun RecurConfig.nextDateAfter(after: LocalDate): LocalDate? {
  var from = after.minus(1, DAY)
  repeat(MAX_ADVANCE_ATTEMPTS) {
    val occurrence = firstDateFrom(from, skipWeekend = false)
    if (occurrence == null || occurrence < from) return null
    val next = firstDateFrom(from)
    if (next != null && next > after) return next
    from = occurrence.plus(1, DAY)
  }
  return null
}

// packages/loot-core/src/shared/schedules.ts getNextDate(): the first occurrence on or after the
// day, or the final one when a limited schedule has run out
fun RecurConfig.firstDateFrom(from: LocalDate, skipWeekend: Boolean = true): LocalDate? {
  val adjust: (LocalDate) -> LocalDate = if (skipWeekend) ::adjustForWeekend else { date -> date }
  for (years in SEARCH_HORIZON_YEARS) {
    val occurrences = occurrences(until = maxOf(from, start).plus(years, YEAR))
    val next = occurrences.dates.firstOrNull { it >= from }
    if (next != null) return adjust(next)
    if (occurrences.exhausted) return occurrences.dates.lastOrNull()?.let(adjust)
  }
  return null
}

// Moving after the weekend shifts a date by up to 2 days, so only the 2 days before can land on
// or after the day
private fun RecurConfig.movedAfterWeekendOnto(day: LocalDate): LocalDate? {
  if (skipWeekend != true || weekendSolveMode == Before) return null
  val earliest = day.minus(2, DAY)
  return occurrences(until = day)
    .dates
    .filter { it >= earliest && it < day }
    .map(::adjustForWeekend)
    .firstOrNull { it >= day }
}

// packages/loot-core/src/shared/schedules.ts getOccurrencesBetween(): the dates from [start] up to
// but not including [end], after moving them off a weekend if configured
fun RecurConfig.occurrencesBetween(start: LocalDate, end: LocalDate): List<LocalDate> {
  if (start >= end) return emptyList()
  val from = start.minus(WEEKEND_SHIFT_DAYS, DAY)
  return occurrences(until = end.plus(WEEKEND_SHIFT_DAYS, DAY))
    .dates
    .asSequence()
    .filter { it >= from }
    .map(::adjustForWeekend)
    .filter { it >= start && it < end }
    .toList()
}

// packages/loot-core/src/server/schedules/app.ts getUpcomingDates()
fun RecurConfig.upcomingDates(from: LocalDate, count: Int): List<LocalDate> {
  for (years in SEARCH_HORIZON_YEARS) {
    val occurrences = occurrences(until = maxOf(from, start).plus(years, YEAR))
    val upcoming = occurrences.dates.filter { it >= from }
    if (upcoming.size >= count || occurrences.exhausted || years == SEARCH_HORIZON_YEARS.last()) {
      return upcoming.take(count).map(::adjustForWeekend)
    }
  }
  return emptyList()
}

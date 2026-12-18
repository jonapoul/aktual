package aktual.budget.budgeting.domain

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.RecurConfig
import aktual.budget.model.RuleAction
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.model.Template
import aktual.budget.model.adjustForWeekend
import aktual.budget.model.firstDateFrom
import aktual.budget.model.occurrencesBetween
import aktual.budget.rules.domain.RuleTransaction
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

private const val FORECAST_MONTHS = 60

// How far either side of a range to look for the occurrence nearest a linked payment. It has to
// reach the occurrence before and after any payment, so it covers schedules that recur as rarely
// as every two years
private const val LINKED_PAYMENT_SEARCH_MONTHS = 25

private const val DAYS_PER_YEAR = 365.25
private const val DAYS_PER_WEEK = 7
private const val MONTHS_PER_YEAR = 12
private const val MAX_PERCENT = 100

private val EARLIEST = LocalDate(1, 1, 1)
private val LATEST = LocalDate(9999, 12, 31)

internal sealed interface ScheduleDate {
  data class Once(val date: LocalDate) : ScheduleDate

  data class Recurring(val config: RecurConfig) : ScheduleDate
}

internal data class TemplateSchedule(
  val id: ScheduleId,
  val name: String?,
  val rule: RuleId,
  val isCompleted: Boolean,
  // The next date as the v_schedules view works it out
  val nextDate: LocalDate?,
  val date: ScheduleDate,
  // Null once the amount condition is removed from the schedule's rule
  val amount: Long?,
  val actions: List<RuleAction>,
)

internal data class ScheduleTransaction(
  val date: LocalDate,
  val schedule: ScheduleId?,
  val amount: Long = 0,
  val category: CategoryId? = null,
)

// What schedule templates read from the budget
internal interface ScheduleData {
  val today: LocalDate

  // The active schedule a template names, by ID or else by name
  fun schedule(template: Template.Schedule): TemplateSchedule?

  // The category's on-budget transactions from [start] up to but not including [end]
  suspend fun categoryTransactions(
    category: CategoryId,
    start: LocalDate,
    end: LocalDate,
  ): List<ScheduleTransaction>

  // On-budget transactions linked to any schedule, with their category
  suspend fun linkedTransactions(start: LocalDate, end: LocalDate): List<ScheduleTransaction>

  // The schedule's rule actions run on [transaction], or null if they can't run
  suspend fun runRule(schedule: TemplateSchedule, transaction: RuleTransaction): RuleTransaction?
}

// packages/loot-core/src/server/budget/schedule-template.ts ScheduleTemplateTarget
internal class ScheduleEntry(
  val template: Template.Schedule,
  val schedule: TemplateSchedule,
  // What one occurrence needs, positive for spending
  val perOccurrence: Long,
  // What's due in the month of the next occurrence
  val target: Long,
  val nextDate: LocalDate?,
  val monthsAway: Int,
  val isPastDue: Boolean,
) {
  val id: ScheduleId = schedule.id
  val isCompleted: Boolean = schedule.isCompleted
  val isRepeating: Boolean = schedule.date is ScheduleDate.Recurring

  fun occurrencesBetween(start: LocalDate, end: LocalDate): List<LocalDate> =
    when (val date = schedule.date) {
      is ScheduleDate.Once -> listOfNotNull(date.date.takeIf { it >= start && it < end })
      is ScheduleDate.Recurring -> date.config.occurrencesBetween(start, end)
    }
}

/**
 * packages/loot-core/src/server/budget/schedule-template.ts runScheduleForecast(): what a
 * category's schedule templates need this month, given the [balance] it already has. Unlike
 * upstream this doesn't split the amount between the schedules, as goals are per category.
 */
internal suspend fun forecastSchedules(
  templates: List<Template.Schedule>,
  month: YearMonth,
  balance: Long,
  category: CategoryMonth,
  isTracking: Boolean,
  data: ScheduleData,
): Long {
  val entries = scheduleEntries(templates, month, category, data)

  // A tracking budget doesn't carry a category's leftover into the next month, so nothing can be
  // saved ahead for a bill: every schedule is budgeted like a full one, in the month it's due.
  // Past-due and completed schedules only matter to the forecast
  val full = entries.filter { (isTracking || it.template.full) && !it.isPastDue && !it.isCompleted }
  val smooth =
    if (isTracking) emptyList() else entries.filter { !it.template.full || it.isCompleted }

  // Full schedules are budgeted in full only when due this month
  val fullContribution = full.sumOf { if (it.monthsAway == 0) it.target else 0L }
  if (smooth.isEmpty()) return fullContribution

  val outflow = monthlyOutflow(smooth, full, month, category, data)
  val steadyRate = max(0.0, ceil(smooth.sumOf { it.monthlyRate() })).toLong()
  return fullContribution + solveForecast(balance, outflow, steadyRate)
}

// createScheduleList(), skipping templates without a schedule
internal suspend fun scheduleEntries(
  templates: List<Template.Schedule>,
  month: YearMonth,
  category: CategoryMonth,
  data: ScheduleData,
): List<ScheduleEntry> = templates.mapNotNull { template ->
  data.schedule(template)?.let { entry(template, it, month, category, data) }
}

internal suspend fun monthlyOutflow(
  smooth: List<ScheduleEntry>,
  full: List<ScheduleEntry>,
  month: YearMonth,
  category: CategoryMonth,
  data: ScheduleData,
): LongArray = MonthlyOutflow(smooth, full, month, category, data).build()

private suspend fun entry(
  template: Template.Schedule,
  schedule: TemplateSchedule,
  month: YearMonth,
  category: CategoryMonth,
  data: ScheduleData,
): ScheduleEntry {
  // The Schedules page shows a schedule without an amount condition as 0, so it's budgeted as 0
  // too, and there is nothing to adjust
  val raw = schedule.amount ?: 0L
  val adjustment = template.adjustment.takeIf { schedule.amount != null }
  val adjusted =
    when {
      adjustment == null -> raw.toDouble()
      template.adjustmentType == Percent -> raw * (1 + adjustment / MAX_PERCENT)
      template.adjustmentType == Fixed ->
        (raw + (if (raw < 0) -1 else 1) * adjustment.toCents()).toDouble()
      else -> raw.toDouble()
    }
  val amount = adjusted.roundToLong()

  val nextDate = schedule.date.firstFrom(month.firstDay, skipWeekend = true)

  // The category is left unset: split children inherit their parent's category unless an action
  // sets one, so this would count every split without one as this category's
  val transaction =
    RuleTransaction(
      account = AccountId(""),
      date = nextDate ?: month.firstDay,
      amount = Amount(amount),
    )
  val result = data.runRule(schedule, transaction)
  val splits = result?.subtransactions.orEmpty().filter { it.category == category.id }
  val sign = if (category.isIncome) 1 else -1
  val perOccurrence =
    sign *
      if (splits.isNotEmpty()) splits.sumOf { it.amount.toLong() }
      else result?.amount?.toLong() ?: amount

  val monthsAway = nextDate?.let { month.monthsUntil(it.yearMonth) } ?: -1
  val isPastDue = monthsAway < 0
  val target =
    if (!schedule.isCompleted && schedule.date is ScheduleDate.Recurring && !isPastDue) {
      perOccurrence * schedule.date.config.countIn(month.plus(monthsAway, MONTH), month.firstDay)
    } else {
      perOccurrence
    }
  return ScheduleEntry(template, schedule, perOccurrence, target, nextDate, monthsAway, isPastDue)
}

// The occurrences from [from] that fall before the end of [month]. A limited schedule that has run
// out keeps giving its last date, which stops the count
private fun RecurConfig.countIn(month: YearMonth, from: LocalDate): Long {
  val end = month.plus(1, MONTH).firstDay
  var count = 0L
  var base = firstDateFrom(from, skipWeekend = false) ?: return 0
  while (adjustForWeekend(base) < end) {
    count++
    val next = firstDateFrom(base.plus(1, DAY), skipWeekend = false) ?: break
    if (next == base) break
    base = next
  }
  return count
}

private fun ScheduleDate.firstFrom(from: LocalDate, skipWeekend: Boolean): LocalDate? =
  when (this) {
    is ScheduleDate.Once -> date
    is ScheduleDate.Recurring -> config.firstDateFrom(from, skipWeekend)
  }

/**
 * What a schedule costs a month in the long run; the forecast's steady rate is the sum of these.
 * Daily and weekly schedules recur every fixed number of days. Monthly and yearly ones count their
 * occurrences over twelve times the interval in whole months, starting the month after the next
 * occurrence, so a schedule that hasn't started yet still counts at its full rate.
 */
private fun ScheduleEntry.monthlyRate(): Double {
  val date = schedule.date
  if (date !is ScheduleDate.Recurring || isCompleted) return 0.0
  val interval = date.config.interval?.takeIf { it > 0 } ?: 1
  return when (date.config.frequency) {
    Daily -> perOccurrence * DAYS_PER_YEAR / MONTHS_PER_YEAR / interval
    Weekly -> perOccurrence * DAYS_PER_YEAR / DAYS_PER_WEEK / MONTHS_PER_YEAR / interval
    Monthly,
    Yearly,
    Unknown -> {
      val months = MONTHS_PER_YEAR * interval
      val from = (nextDate ?: return 0.0).yearMonth.plus(1, MONTH)
      val count = occurrencesBetween(from.firstDay, from.plus(months, MONTH).firstDay).size
      perOccurrence.toDouble() * count / months
    }
  }
}

// buildMonthlyOutflow(): what each month of the forecast window needs to pay out
private class MonthlyOutflow(
  private val smooth: List<ScheduleEntry>,
  // Schedules budgeted in full outside the forecast. Their payments come out of that separate
  // amount, so they aren't this month's spending. Budgeting ahead, their unpaid occurrences before
  // the window are still reserved like the smooth ones', as that money sits in the balance
  private val full: List<ScheduleEntry>,
  private val month: YearMonth,
  private val category: CategoryMonth,
  private val data: ScheduleData,
) {
  private val reserved = smooth + full
  private val outflow = LongArray(FORECAST_MONTHS)
  private val windowStart = month.firstDay
  private val windowEnd = month.plus(FORECAST_MONTHS, MONTH).firstDay
  private val today = data.today
  private val currentMonthStart = today.yearMonth.firstDay
  private val isBudgetingAhead = windowStart > currentMonthStart
  private val sign = if (category.isIncome) 1 else -1
  private val tomorrow = today.plus(1, DAY)
  private val budgetMonthEnd = month.plus(1, MONTH).firstDay
  private val postedEnd = minOf(tomorrow, budgetMonthEnd)

  // Every occurrence any range below asks for, worked out once per schedule
  private val searchStart = searchStart(minOf(windowStart, currentMonthStart))
  private val searchEnd = maxOf(windowEnd, searchEnd(budgetMonthEnd))
  private val occurrences = reserved.associateWith { it.occurrencesBetween(searchStart, searchEnd) }

  private fun ScheduleEntry.between(start: LocalDate, end: LocalDate): List<LocalDate> =
    if (start < searchStart || end > searchEnd) {
      occurrencesBetween(start, end)
    } else {
      occurrences.getValue(this).filter { it >= start && it < end }
    }

  suspend fun build(): LongArray {
    val cutoffs = completedCutoffs()

    // A linked payment already in the carried-over balance (dated before the budget month) settles
    // its nearest occurrence. Only this category's payments count: one booked elsewhere didn't
    // come out of this balance
    val reservedIds = reserved.map { it.id }.toSet()
    val linkedAnywhere =
      data.linkedTransactions(searchStart(windowStart), windowStart).filter {
        it.schedule in reservedIds
      }
    val linkedHere = linkedAnywhere.filter { it.category == category.id }

    // Budgeting the current or a past month, the part of it that already happened needs whichever
    // is larger: the occurrences due by today, or what was actually spent by today
    val posted =
      if (isBudgetingAhead) {
        emptyList()
      } else {
        data.categoryTransactions(category.id, windowStart, postedEnd)
      }

    if (isBudgetingAhead) reservePending(linkedAnywhere, linkedHere, cutoffs)

    var dueByToday = 0L
    for (entry in smooth) {
      val occurrences = entry.between(windowStart, windowEnd).withinCutoff(entry, cutoffs)
      val settledEarly = entry.settled(linkedHere, windowStart, budgetMonthEnd)
      val paidThisMonth =
        if (isBudgetingAhead) {
          0
        } else {
          entry.settled(posted, windowStart, budgetMonthEnd).count { it !in settledEarly }
        }
      var indexInMonth = 0
      for (date in occurrences) {
        if (date in settledEarly) continue
        val index = month.monthsUntil(date.yearMonth)
        val isElapsed =
          !isBudgetingAhead && index == 0 && (date < postedEnd || indexInMonth < paidThisMonth)
        if (index == 0) indexInMonth++
        when {
          isElapsed -> dueByToday += entry.perOccurrence
          index in 0 until FORECAST_MONTHS -> outflow[index] += entry.perOccurrence
        }
      }
    }

    if (!isBudgetingAhead) {
      val fullIds = full.map { it.id }.toSet()
      val spentByToday = posted.filter { it.schedule !in fullIds }.sumOf { sign * it.amount }
      outflow[0] += max(dueByToday, spentByToday)
    }

    // Unlinked transactions count at their own month. Budgeting ahead that's all of them from the
    // budget month on. Otherwise only future ones, as spending posted since a past month belongs
    // to later months' budgets
    val unlinkedStart = if (isBudgetingAhead) windowStart else tomorrow
    val unlinked =
      data.categoryTransactions(category.id, unlinkedStart, windowEnd).filter {
        it.schedule == null
      }
    for (transaction in unlinked) {
      val index = month.monthsUntil(transaction.date.yearMonth)
      if (index in 0 until FORECAST_MONTHS) outflow[index] += sign * transaction.amount
    }
    return outflow
  }

  /**
   * A completed schedule's rule still gives dates, but nothing after the next date it had when it
   * was completed ever happened. Its occurrences count up to that date, or the last payment linked
   * to it in this category if that's later. With neither, nothing counts.
   */
  private suspend fun completedCutoffs(): Map<ScheduleId, LocalDate> {
    val completed = smooth.filter { it.isCompleted }
    if (completed.isEmpty()) return emptyMap()

    // A payment only moves a cutoff when it's after that schedule's next date
    val nextDates = completed.map { it.schedule.nextDate }
    val earliest = if (null in nextDates) null else nextDates.filterNotNull().min()
    val ids = completed.map { it.id }.toSet()
    val start = earliest?.plus(1, DAY) ?: EARLIEST
    val lastPayments =
      data
        .categoryTransactions(category.id, start, LATEST)
        .filter { it.schedule in ids }
        .groupBy { it.schedule }
        .mapValues { [_, payments] -> payments.maxOf { it.date } }

    return completed.associate { entry ->
      val cutoff = listOfNotNull(entry.schedule.nextDate, lastPayments[entry.id]).maxOrNull()
      entry.id to (cutoff ?: EARLIEST)
    }
  }

  private fun List<LocalDate>.withinCutoff(
    entry: ScheduleEntry,
    cutoffs: Map<ScheduleId, LocalDate>,
  ): List<LocalDate> {
    val cutoff = cutoffs[entry.id] ?: return this
    return filter { it <= cutoff }
  }

  /**
   * Budgeting ahead, the carried-over balance still holds money for occurrences due between now and
   * the window that haven't come out of this category yet. Those count against month 0: every
   * occurrence from the next date on, and any before it whose linked payment sits in another
   * category. Occurrences missed before the real current month are ignored.
   */
  private fun reservePending(
    linkedAnywhere: List<ScheduleTransaction>,
    linkedHere: List<ScheduleTransaction>,
    cutoffs: Map<ScheduleId, LocalDate>,
  ) {
    for (entry in reserved) {
      val paidAnywhere = entry.settled(linkedAnywhere, currentMonthStart, windowStart)
      val settledHere = entry.settled(linkedHere, currentMonthStart, windowStart)
      val nextDate = entry.schedule.nextDate
      val pending =
        entry.between(currentMonthStart, windowStart).withinCutoff(entry, cutoffs).count { date ->
          date !in settledHere && (nextDate != null && date >= nextDate || date in paidAnywhere)
        }
      outflow[0] += pending * entry.perOccurrence
    }
  }

  /**
   * settledOccurrences(): which occurrences in [start, end) the schedule's linked payments settle.
   * Each payment goes to the nearest occurrence, so an early payment settles the upcoming one and a
   * late one the previous one. A bill paid in parts is only settled once.
   */
  private fun ScheduleEntry.settled(
    transactions: List<ScheduleTransaction>,
    start: LocalDate,
    end: LocalDate,
  ): Set<LocalDate> {
    val linked = transactions.filter { it.schedule == id }
    if (linked.isEmpty()) return emptySet()

    // On a tie the later occurrence wins
    val nearby = between(searchStart(start), searchEnd(end)).sorted()
    if (nearby.isEmpty()) return emptySet()
    val settled = mutableSetOf<LocalDate>()
    for (transaction in linked) {
      val low =
        nearby.indexOfFirst { it >= transaction.date }.let { if (it < 0) nearby.size else it }
      fun distanceTo(index: Int) = abs(transaction.date.daysUntil(nearby[index]))

      // A payment long before the first occurrence isn't for it
      if (low == 0 && nearby.size > 1) {
        val interval = nearby[0].daysUntil(nearby[1])
        if (distanceTo(0) * 2 > interval) continue
      }
      val nearest =
        if (low == nearby.size || low > 0 && distanceTo(low - 1) < distanceTo(low)) {
          nearby[low - 1]
        } else {
          nearby[low]
        }
      if (nearest >= start && nearest < end) settled += nearest
    }
    return settled
  }
}

private fun searchStart(start: LocalDate): LocalDate =
  start.yearMonth.minus(LINKED_PAYMENT_SEARCH_MONTHS, MONTH).firstDay

private fun searchEnd(end: LocalDate): LocalDate =
  end.yearMonth.plus(LINKED_PAYMENT_SEARCH_MONTHS, MONTH).firstDay

/**
 * solveForecast(): this month's contribution, given the starting balance, what each month of the
 * window pays out (negative where an unlinked inflow offsets it) and the steady rate. It's the
 * smallest of two kinds of plan that each keep the projected balance from going negative.
 *
 * Using up a surplus: anything above the smallest balance the steady rate can keep from going
 * negative is used before asking for more. Nothing is taken back out of the category.
 *
 * Catching up: a constant contribution through some month k, then the steady rate. The catch-up
 * ends in a month whose bills reach the steady rate, as that's what the money is saved for.
 */
internal fun solveForecast(balance: Long, outflow: LongArray, steadyRate: Long): Long {
  val months = outflow.size
  val cumulative = DoubleArray(months)
  var total = 0.0
  for (i in 0 until months) {
    total += outflow[i]
    cumulative[i] = total
  }
  // How far the bills through month i run ahead of the steady rate
  val ahead = DoubleArray(months) { cumulative[it] - steadyRate.toDouble() * (it + 1) }
  val required = max(0.0, ahead.maxOrNull() ?: 0.0)

  val surplus = balance - required
  var best = if (surplus > 0) max(0.0, steadyRate - surplus) else Double.POSITIVE_INFINITY
  var fallback = Double.POSITIVE_INFINITY

  // The balance the steady rate needs at the end of month i to cover every month after it
  val neededAfter = DoubleArray(months)
  var laterAhead = Double.NEGATIVE_INFINITY
  for (i in months - 1 downTo 0) {
    neededAfter[i] = max(0.0, laterAhead - ahead[i])
    laterAhead = max(laterAhead, ahead[i])
  }

  var coversSoFar = 0.0
  for (k in 0 until months) {
    coversSoFar = max(coversSoFar, ceil((cumulative[k] - balance) / (k + 1)))
    val contribution = max(coversSoFar, ceil((cumulative[k] + neededAfter[k] - balance) / (k + 1)))
    if (outflow[k] >= steadyRate) {
      if (contribution < best) best = contribution
    } else if (contribution < fallback) {
      fallback = contribution
    }
  }
  return (if (best < Double.POSITIVE_INFINITY) best else fallback).toLong()
}

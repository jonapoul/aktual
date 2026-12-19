package aktual.budget.reports.vm

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.PayeeId
import aktual.budget.model.RecurConfig
import aktual.budget.model.ScheduleId
import aktual.budget.model.adjustForWeekend
import aktual.budget.model.occurrences
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlinx.serialization.json.Json

private const val MAX_OCCURRENCE_ITERATIONS = 10_000
internal const val POSTED_LOOKBACK_DAYS = 2

// A skipped weekend can pull an occurrence back by up to two days, so expand a little past the end
private const val WEEKEND_MARGIN_DAYS = 3

internal sealed interface ScheduleDate {
  value class Single(val date: LocalDate) : ScheduleDate

  value class Recurring(val config: RecurConfig) : ScheduleDate
}

internal value class ForecastSchedule(
  val id: ScheduleId,
  val name: String? = null,
  val nextDate: LocalDate?,
  val date: ScheduleDate,
  // Null for schedules without an account
  val account: AccountId?,
  val payee: PayeeId?,
  val amount: Long,
  // Posted transactions only count on the exact day, rather than up to two days early
  val exactDate: Boolean,
)

internal value class ForecastOccurrence(
  val scheduleId: ScheduleId,
  val account: AccountId?,
  val date: LocalDate,
  val amount: Long,
  val payee: PayeeId? = null,
  // The mirrored leg of a transfer schedule
  val isTransfer: Boolean = false,
  val scheduleName: String? = null,
  // Set on both legs of a transfer schedule
  val isTransferSchedule: Boolean = false,
)

internal value class ForecastParams(
  val title: String?,
  val start: YearMonth,
  val end: YearMonth,
  val granularity: ForecastGranularity,
  val today: LocalDate,
  val zeroBased: Boolean = false,
  // Narrower than the months when the forecast starts today
  val firstDay: LocalDate = start.firstDay,
  val lastDay: LocalDate = end.lastDay,
)

private val lenientJson = Json { ignoreUnknownKeys = true }

// _date is either a plain "YYYY-MM-DD" or a RecurConfig JSON object
internal fun parseScheduleDate(raw: String?): ScheduleDate? {
  raw ?: return null
  return runCatching {
    if (raw.trimStart().startsWith("{")) {
      ScheduleDate.Recurring(lenientJson.decodeFromString(RecurConfig.serializer(), raw))
    } else {
      ScheduleDate.Single(LocalDate.parse(raw))
    }
  }
    .getOrNull()
}

// packages/loot-core/src/server/forecast/forecast-schedules.ts getFutureOccurrenceDates()
internal fun futureOccurrenceDates(schedule: ForecastSchedule, end: LocalDate): List<LocalDate> =
  when (val date = schedule.date) {
    is Single -> if (date.date <= end) listOf(date.date) else emptyList()
    is Recurring -> schedule.nextDate?.let { recurringDates(date.config, it, end) }.orEmpty()
  }

private fun recurringDates(
  config: RecurConfig,
  nextDate: LocalDate,
  end: LocalDate,
): List<LocalDate> {
  val raw = config.occurrences(until = end.plus(WEEKEND_MARGIN_DAYS, DAY))

  // packages/loot-core/src/shared/schedules.ts getNextDate(): the first occurrence on or after
  // the day, or the final one when a limited schedule has run out
  fun nextOnOrAfter(day: LocalDate): LocalDate? {
    val index = raw.dates.binarySearch(day).let { if (it < 0) -it - 1 else it }
    val occurrence = raw.dates.getOrNull(index) ?: raw.dates.lastOrNull()?.takeIf { raw.exhausted }
    return occurrence?.let(config::adjustForWeekend)
  }

  val dates = mutableListOf(nextDate)
  val seen = mutableSetOf(nextDate)
  var day = nextDate
  var iterations = 0
  while (day <= end && iterations < MAX_OCCURRENCE_ITERATIONS) {
    iterations++
    val next = nextOnOrAfter(day)?.takeIf { it <= end } ?: break
    if (seen.add(next)) {
      dates += next
      day = next.plus(1, DAY)
    } else {
      day = day.plus(1, DAY)
    }
  }
  return dates
}

// packages/loot-core/src/server/forecast/forecast-schedules.ts buildFutureScheduleOccurrences().
// Rules aren't run against the simulated transactions, so they keep the schedule's own account,
// payee and amount. Transfer schedules get a mirrored leg in the other account.
internal fun buildScheduleOccurrences(
  schedules: List<ForecastSchedule>,
  end: LocalDate,
  transferAccounts: Map<PayeeId, AccountId>,
  postedDates: Map<ScheduleId, List<LocalDate>>,
  // Each account's own transfer payee, for the mirrored leg
  transferPayees: Map<AccountId, PayeeId> = emptyMap(),
): List<ForecastOccurrence> {
  val occurrences = mutableListOf<ForecastOccurrence>()
  for (schedule in schedules) {
    val posted = postedDates[schedule.id].orEmpty()
    val transferAccount =
      schedule.payee?.let(transferAccounts::get)?.takeIf {
        schedule.account != null && it != schedule.account
      }

    val dates =
      futureOccurrenceDates(schedule, end).filter { date ->
        val matchStart = if (schedule.exactDate) date else date.minus(POSTED_LOOKBACK_DAYS, DAY)
        posted.none { it in matchStart..date }
      }

    for (date in dates) {
      occurrences +=
        ForecastOccurrence(
          scheduleId = schedule.id,
          account = schedule.account,
          date = date,
          amount = schedule.amount,
          payee = schedule.payee,
          scheduleName = schedule.name,
          isTransferSchedule = transferAccount != null,
        )
      if (transferAccount != null) {
        occurrences +=
          ForecastOccurrence(
            scheduleId = schedule.id,
            account = transferAccount,
            date = date,
            amount = -schedule.amount,
            payee = schedule.account?.let(transferPayees::get),
            isTransfer = true,
            scheduleName = schedule.name,
            isTransferSchedule = true,
          )
      }
    }
  }
  return occurrences
}

// packages/loot-core/src/server/forecast/forecast-projection.ts projectForecastData() and
// packages/desktop-client/src/components/reports/reports/balanceForecastChartData.ts. The chart
// only shows the combined balance, so accounts are summed up front. accounts contains null when
// schedules without an account are included.
internal fun calculateBalanceForecast(
  params: ForecastParams,
  accounts: Set<AccountId?>,
  startingBalances: Map<AccountId, Long>,
  dailyTotals: Map<LocalDate, Long>,
  occurrences: List<ForecastOccurrence>,
): BalanceForecastData {
  val forecastStart = params.firstDay
  val forecastEnd = params.lastDay
  val firstForecastDate =
    if (forecastEnd < params.today) forecastStart else maxOf(forecastStart, params.today)

  val included = occurrences.filter {
    it.account in accounts && it.date in firstForecastDate..forecastEnd
  }
  val scheduledByDay =
    included.groupingBy { it.date }.fold(0L) { total, occurrence -> total + occurrence.amount }

  val openingBalance = accounts.sumOf { account -> account?.let(startingBalances::get) ?: 0L }
  var balance = openingBalance
  var recordedNet = 0L
  val daily = LinkedHashMap<LocalDate, Amount>()
  for (day in forecastStart..forecastEnd) {
    val recorded = dailyTotals[day] ?: 0L
    recordedNet += recorded
    balance += recorded + (scheduledByDay[day] ?: 0L)
    daily[day] = Amount(balance)
  }

  return BalanceForecastData(
    title = params.title,
    start = params.start,
    end = params.end,
    granularity = params.granularity,
    source = Schedules,
    items = if (accounts.isEmpty()) persistentMapOf() else daily.byGranularity(params.granularity),
    today = params.today,
    scheduledCount = included.distinctBy { it.date to it.scheduleId }.size,
    zeroBased = params.zeroBased,
    contributors =
      if (accounts.isEmpty()) {
        null
      } else {
        summarizeForecastContributors(
          included = included,
          openingBalance = openingBalance,
          recordedNet = recordedNet,
          endingBalance = balance,
        )
      },
  )
}

// packages/loot-core/src/server/forecast/forecast-tracking-budget.ts
// projectTrackingBudgetForecast(). Each month adds its budgeted income and takes away its budgeted
// expenses, starting from the whole on-budget balance.
internal fun calculateTrackingBudgetForecast(
  params: ForecastParams,
  onBudgetBalance: Long,
  budgetedIncome: Map<YearMonth, Long>,
  budgetedExpenses: Map<YearMonth, Long>,
): BalanceForecastData {
  var balance = onBudgetBalance
  val items =
    (params.start..params.end).associate { month ->
      balance += (budgetedIncome[month] ?: 0L) - (budgetedExpenses[month] ?: 0L)
      month.firstDay to Amount(balance)
    }
  return BalanceForecastData(
    title = params.title,
    start = params.start,
    end = params.end,
    granularity = Monthly,
    source = TrackingBudget,
    items = items.toImmutableMap(),
    today = params.today,
    scheduledCount = 0,
    zeroBased = params.zeroBased,
  )
}

// Monthly points are the balance at the end of each month, keyed by its first day
private fun Map<LocalDate, Amount>.byGranularity(granularity: ForecastGranularity) =
  when (granularity) {
    Daily -> toImmutableMap()
    Monthly,
    Unknown ->
      entries
        .groupBy { it.key.yearMonth }
        .entries
        .associate { [month, days] -> month.firstDay to days.maxBy { it.key }.value }
        .toImmutableMap()
  }

internal const val DEFAULT_FORECAST_MONTHS = 12

// packages/desktop-client/src/components/reports/reports/BalanceForecast.tsx. Older widgets saved
// startDate and endDate months instead of a time frame
fun BalanceForecastReportMeta.forecastTimeFrame(): TimeFrame? {
  if (timeFrame != null) return timeFrame
  val start = startDate?.let(YearMonth.Formats.ISO::parseOrNull) ?: return null
  val end = endDate?.let(YearMonth.Formats.ISO::parseOrNull) ?: return null
  return TimeFrame(start, end, Static)
}

// packages/desktop-client/src/components/reports/reports/balanceForecastRange.ts. Only schedule
// forecasts can start today
fun BalanceForecastReportMeta.startsTodayMonths(isTracking: Boolean): Int? =
  monthsFromToday?.takeIf {
    it > 0 && !isTracking
  }

// The day range of a forecast starting today, ending the day before the anniversary
internal fun forecastDaysFromToday(today: LocalDate, months: Int): LocalDateRange =
  today..today.plus(months, MONTH).minus(1, DAY)

// Starting today keeps the length of the saved range. Stopping goes back to a static range of the
// same length from this month, like upstream's onToggleStartToday()
fun BalanceForecastReportMeta.withStartToday(
  enabled: Boolean,
  currentMonth: YearMonth,
): BalanceForecastReportMeta =
  if (enabled) {
    val timeFrame = forecastTimeFrame()
    val months = timeFrame?.let { it.start.monthsUntil(it.end) + 1 } ?: DEFAULT_FORECAST_MONTHS
    copy(monthsFromToday = months.coerceAtLeast(1))
  } else {
    withStaticMonths(currentMonth)
  }

// Tracking budget forecasts don't start today, so switching to one keeps the length as a static
// range
fun BalanceForecastReportMeta.withSource(
  source: ForecastSource,
  currentMonth: YearMonth,
): BalanceForecastReportMeta {
  val updated = copy(source = source)
  return if (source == TrackingBudget) updated.withStaticMonths(currentMonth) else updated
}

private fun BalanceForecastReportMeta.withStaticMonths(currentMonth: YearMonth) =
  when (val months = monthsFromToday?.takeIf { it > 0 }) {
    null -> copy(monthsFromToday = null)
    else ->
      copy(
        monthsFromToday = null,
        timeFrame = TimeFrame(currentMonth, currentMonth.plus(months - 1, MONTH), Static),
      )
  }

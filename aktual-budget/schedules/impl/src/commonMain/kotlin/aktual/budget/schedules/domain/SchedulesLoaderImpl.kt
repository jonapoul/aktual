package aktual.budget.schedules.domain

import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.db.schedules.GetAllActive
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.AmountOperator
import aktual.budget.model.Operator
import aktual.budget.model.Operator.IsApprox
import aktual.budget.model.PayeeId
import aktual.budget.model.RecurConfig
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.model.SyncedPrefKey.Global.UpcomingScheduledTransactionLength
import aktual.budget.model.UpcomingLength
import aktual.budget.model.adjustForWeekend
import aktual.budget.model.occurrences
import aktual.budget.model.upcomingDays
import aktual.core.utils.Calendar
import aktual.di.BudgetScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@ContributesBinding(BudgetScope::class)
class SchedulesLoaderImpl(
  private val scheduleDao: ScheduleDao,
  private val accountDao: AccountDao,
  private val payeeDao: PayeeDao,
  private val preferencesDao: PreferencesDao,
  private val calendar: Calendar,
) : SchedulesLoader {
  override suspend fun load(): ImmutableList<Schedule> {
    val rows = scheduleDao.getAll()
    val latestTxDates = scheduleDao.latestTransactionDates(rows.minFromDate(calendar.today()))
    val globalLength = preferencesDao[UpcomingScheduledTransactionLength].toUpcomingLength()
    return toSchedules(rows, latestTxDates, globalLength)
  }

  override fun observe(): Flow<ImmutableList<Schedule>> =
    scheduleDao
      .observeAll()
      .flatMapLatest { rows ->
        combine(
          scheduleDao.observeLatestTransactionDates(rows.minFromDate(calendar.today())),
          preferencesDao.observe(UpcomingScheduledTransactionLength),
        ) { latestTxDates, globalLength ->
          toSchedules(rows, latestTxDates, globalLength.toUpcomingLength())
        }
      }
      .distinctUntilChanged()

  override fun observeUpcomingLength(): Flow<UpcomingLength> =
    preferencesDao
      .observe(UpcomingScheduledTransactionLength)
      .map { it.toUpcomingLength() ?: DefaultUpcomingLength }
      .distinctUntilChanged()

  override suspend fun ownerOf(rule: RuleId): ScheduleId? = scheduleDao.idByRule(rule)

  override suspend fun load(id: ScheduleId): Schedule? {
    val today = calendar.today()
    val row = scheduleDao[id] ?: return null
    val payeeNames = payeeDao.getAllActive().associate { it.id to it.name }
    val accountNames = accountDao.nameMap()
    val fromDate = row.next_date?.minus(value = 2, unit = DAY) ?: today
    val latestTxDates = scheduleDao.latestTransactionDates(fromDate)
    val globalLength = preferencesDao[UpcomingScheduledTransactionLength].toUpcomingLength()
    return toSchedule(row, today, payeeNames, accountNames, latestTxDates, globalLength)
  }

  private suspend fun toSchedules(
    rows: List<GetAllActive>,
    latestTxDates: Map<ScheduleId, LocalDate>,
    globalLength: UpcomingLength?,
  ): ImmutableList<Schedule> {
    val today = calendar.today()
    val payeeNames = payeeDao.getAllActive().associate { it.id to it.name }
    val accountNames = accountDao.nameMap()
    return rows
      .mapNotNull { toSchedule(it, today, payeeNames, accountNames, latestTxDates, globalLength) }
      .sortedWith(compareBy({ it.nextDate }, { it.status.ordinal }))
      .toImmutableList()
  }

  @Suppress("ReturnCount", "LongParameterList")
  private fun toSchedule(
    row: GetAllActive,
    today: LocalDate,
    payeeNames: Map<PayeeId, String?>,
    accountNames: Map<AccountId, String?>,
    latestTxDates: Map<ScheduleId, LocalDate>,
    globalLength: UpcomingLength?,
  ): Schedule? {
    val nextDate = row.next_date ?: return null
    val ruleId = row.rule ?: return null
    val payeeId = row._payee ?: return null
    val accountId = row._account?.let { AccountId(it) } ?: return null

    val payeeName = payeeNames[payeeId] ?: return null
    val accountName = accountNames[accountId].orEmpty()

    val amount = row._amount?.toLongOrNull()?.let { Amount(it) } ?: Zero
    val amountOp =
      row._amountOp?.let { runCatching { Operator.parse(it) as? AmountOperator }.getOrNull() }
        ?: IsApprox

    val customUpcomingLength = row.custom_upcoming_length

    return Schedule(
      id = row.id,
      name = row.name,
      ruleId = ruleId,
      nextDate = nextDate,
      isCompleted = row.completed == true,
      postsTransaction = row.posts_transaction == true,
      customUpcomingLength = customUpcomingLength,
      payeeId = payeeId,
      payeeName = payeeName,
      accountId = accountId,
      accountName = accountName,
      amount = amount,
      amountOp = amountOp,
      date = parseDateField(row._date, nextDate),
      status = row.status(nextDate, today, latestTxDates, globalLength),
    )
  }

  // _date is either a plain "YYYY-MM-DD" or a RecurConfig JSON object {"start":"YYYY-MM-DD",...}
  private fun parseDateField(raw: String?, fallback: LocalDate): LocalDate {
    raw ?: return fallback
    return when (val element = Json.parseToJsonElement(raw)) {
      is JsonNull,
      is JsonArray -> {
        log.e { "Got unexpected JSON data format in $element" }
        fallback
      }

      is JsonObject -> Json.decodeFromJsonElement(RecurConfig.serializer(), element).start

      is JsonPrimitive -> LocalDate.parse(element.content)
    }
  }
}

// Fetch transactions for all schedules in one query using the earliest possible fromDate
internal fun List<GetAllActive>.minFromDate(today: LocalDate): LocalDate =
  mapNotNull { it.next_date }.minOrNull()?.minus(value = 2, unit = DAY) ?: today

// Mirrors getStatus() in packages/loot-core/src/shared/schedules.ts
internal fun GetAllActive.status(
  nextDate: LocalDate,
  today: LocalDate,
  latestTxDates: Map<ScheduleId, LocalDate>,
  globalLength: UpcomingLength?,
): ScheduleStatus {
  val hasTransaction = latestTxDates[id]?.let { it >= matchStartDate(nextDate) } == true
  val upcomingLength = custom_upcoming_length ?: globalLength ?: DefaultUpcomingLength
  val upcomingDays = upcomingLength.upcomingDays(today)
  return when {
    completed == true -> Completed
    hasTransaction -> Paid
    nextDate == today -> Due
    nextDate > today && nextDate <= today.plus(value = upcomingDays, unit = DAY) -> Upcoming
    nextDate < today -> Missed
    else -> Scheduled
  }
}

// packages/loot-core/src/shared/schedules.ts getScheduleOccurrenceMatchStartDate(). Fixed dates and
// schedules that post their own transactions match from the next date. Others look back 2 days for
// early payments, but only to the day after the previous occurrence, so a transaction for that one
// doesn't also pay this one
internal fun GetAllActive.matchStartDate(nextDate: LocalDate): LocalDate {
  val dateCondOp = _conditions?.firstOrNull { it.field == Date }?.operator
  if (dateCondOp == Is || posts_transaction == true) return nextDate
  val lookbackStart = nextDate.minus(value = 2, unit = DAY)
  val previous = recurConfig()?.occurrencesBetween(lookbackStart, nextDate)?.maxOrNull()
  return previous?.plus(value = 1, unit = DAY)?.let { maxOf(it, lookbackStart) } ?: lookbackStart
}

private fun GetAllActive.recurConfig(): RecurConfig? {
  val raw = _date ?: return null
  return runCatching {
    (Json.parseToJsonElement(raw) as? JsonObject)?.let {
      Json.decodeFromJsonElement(RecurConfig.serializer(), it)
    }
  }
    .getOrNull()
}

// packages/loot-core/src/shared/schedules.ts getOccurrencesBetween(): occurrences from [start] up
// to but not including [end], after moving them off a weekend
private fun RecurConfig.occurrencesBetween(start: LocalDate, end: LocalDate): List<LocalDate> =
  occurrences(until = end.plus(value = WEEKEND_SHIFT_PAD_DAYS, unit = DAY))
    .dates
    .map(::adjustForWeekend)
    .filter { it >= start && it < end }

private const val WEEKEND_SHIFT_PAD_DAYS = 3

// DEFAULT_UPCOMING_SCHEDULE_DAYS in packages/loot-core/src/shared/schedules.ts
val DefaultUpcomingLength: UpcomingLength = UpcomingLength.Days(count = 7)

internal fun String?.toUpcomingLength(): UpcomingLength? =
  this?.let { runCatching { UpcomingLength.decode(it) }.getOrNull() }

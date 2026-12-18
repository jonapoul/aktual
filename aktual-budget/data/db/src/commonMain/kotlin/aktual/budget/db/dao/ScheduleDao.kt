package aktual.budget.db.dao

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.CategoryTransactionsBetween
import aktual.budget.db.GetBaseNextDate
import aktual.budget.db.ScheduleTransactionsBetween
import aktual.budget.db.TransactionDatesFromDate
import aktual.budget.db.schedules.GetAllActive
import aktual.budget.db.withResult
import aktual.budget.db.withoutResult
import aktual.budget.model.CategoryId
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.model.ScheduleJsonPathIndex
import aktual.budget.model.ScheduleNextDateId
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

@Inject
class ScheduleDao(database: BudgetDatabase) {
  private val schedules = database.schedulesQueries
  private val nextDates = database.schedulesNextDateQueries
  private val jsonPaths = database.schedulesJsonPathsQueries
  private val transactions = database.transactionsQueries

  suspend fun name(id: ScheduleId): String? = schedules.withResult {
    getName(id).awaitAsOneOrNull()?.name
  }

  suspend fun getAll(): List<GetAllActive> = schedules.withResult { getAllActive().awaitAsList() }

  // The category's on-budget transactions from [start] up to but not including [end]
  suspend fun categoryTransactionsBetween(
    category: CategoryId,
    start: LocalDate,
    end: LocalDate,
  ): List<CategoryTransactionsBetween> = schedules.withResult {
    categoryTransactionsBetween(category, start, end).awaitAsList()
  }

  // On-budget transactions linked to a schedule, from [start] up to but not including [end]
  suspend fun scheduleTransactionsBetween(
    start: LocalDate,
    end: LocalDate,
  ): List<ScheduleTransactionsBetween> = schedules.withResult {
    scheduleTransactionsBetween(start, end).awaitAsList()
  }

  fun observeAll(): Flow<List<GetAllActive>> =
    schedules.getAllActive().asFlow().map { it.awaitAsList() }.distinctUntilChanged()

  suspend operator fun get(id: ScheduleId): GetAllActive? = schedules.withResult {
    getActive(id, ::GetAllActive).awaitAsOneOrNull()
  }

  // The schedule that owns this rule, if any
  suspend fun idByRule(rule: RuleId): ScheduleId? = schedules.withResult {
    getIdByRule(rule).awaitAsList().firstOrNull()
  }

  // The active schedule already using this name, if any
  suspend fun idByName(name: String): ScheduleId? = schedules.withResult {
    getIdByName(name).awaitAsList().firstOrNull()
  }

  suspend fun nextDateId(id: ScheduleId): ScheduleNextDateId? = baseNextDate(id)?.id

  suspend fun baseNextDate(id: ScheduleId): GetBaseNextDate? = nextDates.withResult {
    getBaseNextDate(id).awaitAsList().firstOrNull()
  }

  // schedules_json_paths isn't synced, so it's kept up to date locally whenever a schedule's rule
  // changes. Mirrors onRuleUpdate() in packages/loot-core/src/server/schedules/app.ts
  suspend fun setJsonPaths(
    id: ScheduleId,
    payee: ScheduleJsonPathIndex?,
    account: ScheduleJsonPathIndex?,
    amount: ScheduleJsonPathIndex?,
    date: ScheduleJsonPathIndex?,
  ) = jsonPaths.withoutResult {
    insert(schedule_id = id, payee = payee, account = account, amount = amount, date = date)
  }

  // The latest transaction date per schedule, on or after fromDate. Pass the earliest fromDate of
  // all schedules, callers check each schedule's own threshold
  suspend fun latestTransactionDates(fromDate: LocalDate): Map<ScheduleId, LocalDate> =
    transactions.withResult { transactionDatesFromDate(fromDate).awaitAsList() }.latestDates()

  fun observeLatestTransactionDates(fromDate: LocalDate): Flow<Map<ScheduleId, LocalDate>> =
    transactions
      .transactionDatesFromDate(fromDate)
      .asFlow()
      .map { it.awaitAsList().latestDates() }
      .distinctUntilChanged()

  private fun List<TransactionDatesFromDate>.latestDates(): Map<ScheduleId, LocalDate> {
    val result = mutableMapOf<ScheduleId, LocalDate>()
    for (row in this) {
      val scheduleId = row.schedule
      val date = row.date ?: continue
      val existing = result[scheduleId]
      if (existing == null || date > existing) result[scheduleId] = date
    }
    return result
  }
}

package aktual.budget.schedules.vm.list

import aktual.budget.db.dao.DatabaseTables.RULES
import aktual.budget.db.dao.DatabaseTables.SCHEDULES
import aktual.budget.model.LocalChange
import aktual.budget.model.ScheduleSort
import aktual.budget.model.tombstone
import aktual.budget.model.untombstone
import aktual.budget.schedules.domain.Schedule
import aktual.budget.schedules.domain.ScheduleTransactionPoster
import aktual.budget.schedules.domain.SchedulesLoader
import aktual.budget.schedules.vm.edit.ScheduleWriter
import aktual.budget.utils.BudgetSync
import aktual.core.utils.Calendar
import aktual.core.utils.requireMessage
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.SchedulePreferences
import aktual.prefs.asStateFlow
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class ListSchedulesViewModel
internal constructor(
  loader: SchedulesLoader,
  private val budgetSync: BudgetSync,
  private val writer: ScheduleWriter,
  private val poster: ScheduleTransactionPoster,
  private val preferences: SchedulePreferences,
  calendar: Calendar,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  private val mutableQuery = MutableStateFlow("")
  val query: StateFlow<String> = mutableQuery

  private val mutableEvents =
    MutableSharedFlow<ListSchedulesEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<ListSchedulesEvent> = mutableEvents.asSharedFlow()

  val state: StateFlow<ListSchedulesState> =
    retries
      .onStart { emit(Unit) }
      .flatMapLatest {
        combine(
            loader.observe(),
            preferences.showCompleted.asFlow(),
            preferences.sortField.asFlow(),
            preferences.sortDirection.asFlow(),
            mutableQuery,
          ) { schedules, includeCompleted, sortField, sortDirection, query ->
            val visible =
              if (includeCompleted) {
                schedules
              } else {
                schedules.filterNot { it.isCompleted }
              }
            val sort = ScheduleSort(sortField, sortDirection)
            val trimmed = query.trim()
            if (visible.isEmpty()) {
              Empty
            } else {
              val matching = visible.filter { trimmed.isEmpty() || it.matches(trimmed) }
              Success(matching.sortedWith(sort.comparator()).toImmutableList(), sort, trimmed)
            }
          }
          .onStart<ListSchedulesState> { emit(Loading) }
          .catch { e ->
            log.e(e) { "Failed loading schedules" }
            emit(Failure(e.requireMessage()))
          }
      }
      .stateIn(viewModelScope, Eagerly, initialValue = Loading)

  val showCompleted: StateFlow<Boolean> = preferences.showCompleted.asStateFlow(viewModelScope)

  val today: StateFlow<LocalDate> =
    calendar
      .observeToday()
      .stateIn(viewModelScope, WhileSubscribed(stopTimeoutMillis = 5_000), calendar.today())

  fun setQuery(query: String) {
    mutableQuery.update { query }
  }

  fun retry() {
    retries.tryEmit(Unit)
  }

  // deleteSchedule() in packages/loot-core/src/server/schedules/app.ts
  fun delete(schedule: Schedule) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          budgetSync(schedule.tombstones(::tombstone))
          mutableEvents.tryEmit(ListSchedulesEvent.Deleted(schedule))
          log.i { "Deleted schedule ${schedule.id}" }
        },
        onFailure = { e ->
          log.e(e) { "Failed deleting schedule ${schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.DeleteFailed(schedule))
        },
      )
    }
  }

  fun undoDelete(schedule: Schedule) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          budgetSync(schedule.tombstones(::untombstone))
          log.i { "Restored schedule ${schedule.id}" }
        },
        onFailure = { e ->
          log.e(e) { "Failed restoring schedule ${schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.RestoreFailed(schedule))
        },
      )
    }
  }

  fun complete(schedule: Schedule) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          writer.complete(schedule.id)
          mutableEvents.tryEmit(ListSchedulesEvent.Completed(schedule))
        },
        onFailure = { e ->
          log.e(e) { "Failed completing schedule ${schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.CompleteFailed(schedule))
        },
      )
    }
  }

  fun undoComplete(schedule: Schedule) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = { writer.uncomplete(schedule.id) },
        onFailure = { e ->
          log.e(e) { "Failed undoing completion of schedule ${schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.RestoreFailed(schedule))
        },
      )
    }
  }

  fun restart(schedule: Schedule) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = { writer.restart(schedule.id) },
        onFailure = { e ->
          log.e(e) { "Failed restarting schedule ${schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.RestartFailed(schedule))
        },
      )
    }
  }

  fun post(schedule: Schedule, date: LocalDate) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          val posted = poster.post(schedule.id, date)
          mutableEvents.tryEmit(ListSchedulesEvent.Posted(schedule, posted))
        },
        onFailure = { e ->
          log.e(e) { "Failed posting schedule ${schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.PostFailed(schedule))
        },
      )
    }
  }

  fun undoPost(event: ListSchedulesEvent.Posted) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = { poster.unpost(event.posted) },
        onFailure = { e ->
          log.e(e) { "Failed undoing post of schedule ${event.schedule.id}" }
          mutableEvents.tryEmit(ListSchedulesEvent.UnpostFailed(event.schedule))
        },
      )
    }
  }

  fun setSort(sort: ScheduleSort) {
    viewModelScope.launch {
      preferences.sortField.set(sort.field)
      preferences.sortDirection.set(sort.direction)
    }
  }

  fun setShowCompleted(show: Boolean) {
    viewModelScope.launch { preferences.showCompleted.set(show) }
  }

  private fun Schedule.matches(query: String): Boolean =
    name?.contains(query, ignoreCase = true) == true ||
      payeeName.contains(query, ignoreCase = true) ||
      accountName.contains(query, ignoreCase = true)

  private fun ScheduleSort.comparator(): Comparator<Schedule> {
    val byField =
      when (field) {
        NextDate -> compareBy<Schedule> { it.nextDate }.thenBy { it.status.ordinal }
        Name -> compareBy(nullsLast()) { it.name?.lowercase() }
        Payee -> compareBy { it.payeeName.lowercase() }
        Account -> compareBy { it.accountName.lowercase() }
        Amount -> compareBy { it.amount }
        Status -> compareBy { it.status.ordinal }
      }
    return direction.apply(byField).thenBy { it.nextDate }
  }
}

private fun Schedule.tombstones(change: (String, String) -> LocalChange): List<LocalChange> =
  listOf(change(RULES, ruleId.value), change(SCHEDULES, id.value))

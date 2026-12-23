package aktual.budget.sync.domain

import aktual.budget.db.dao.SyncDao
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.LocalChange
import aktual.budget.model.SyncState
import aktual.budget.model.SyncState.SyncFailed
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.budget.utils.SyncEvents
import aktual.budget.utils.SyncHistoryHolder
import aktual.budget.utils.SyncStateHolder
import aktual.core.model.ForegroundStateHolder
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetScope
import aktual.log
import aktual.prefs.AppPreferences
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.OnGraphClose
import dev.zacsweers.metro.OnGraphInit
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

@SingleIn(BudgetScope::class)
@ContributesBinding(BudgetScope::class, binding<BudgetSync>())
class BudgetSyncImpl
internal constructor(
  private val syncStateHolder: SyncStateHolder,
  private val syncHistoryHolder: SyncHistoryHolder,
  private val syncer: IncrementalSyncer,
  private val scope: BudgetCoroutineScope,
  private val prefs: AppPreferences,
  private val syncDao: SyncDao,
  private val budgetMetadata: BudgetLocalPreferences,
  private val syncEvents: SyncEvents,
  private val foregroundState: ForegroundStateHolder,
) : BudgetSync {
  // The job and its state change together, so a job that's been replaced can't change the state
  private val current = MutableStateFlow(CurrentSync())

  // Fetch anything that changed on the server since the budget was last open
  fun initialize() {
    scope.launch { rebuildScheduleJsonPaths() }
    schedule()
    // Fetch what changed on other devices while the app was in the background
    scope.launch { foregroundState.drop(1).filter { it }.collect { schedule() } }
  }

  private suspend fun rebuildScheduleJsonPaths() =
    runSuspendCatching(syncDao::rebuildScheduleJsonPaths).onFailure { e ->
      // The database closes with the budget, which can happen while this is still running
      currentCoroutineContext().ensureActive()
      log.e(e) { "Failed rebuilding schedule JSON paths" }
    }

  override suspend fun invoke(changes: List<LocalChange>) {
    syncDao.sendMessages(changes)
    schedule()
  }

  override fun schedule() {
    // Only starts once it's stored, so a concurrent call always sees it to cancel it
    val job = scope.launch(start = LAZY) { scheduleSync(coroutineContext.job) }
    current.getAndUpdate { it.copy(job = job) }.job?.cancel()
    job.start()
  }

  override fun cancel() {
    current.getAndUpdate { CurrentSync() }.job?.cancel()
    publishState()
  }

  fun close() {
    cancel()
    syncHistoryHolder.clear()
  }

  private suspend fun scheduleSync(job: Job) {
    if (CloudFileId !in budgetMetadata) {
      log.d { "Local-only budget, skipping sync" }
      syncEvents.complete(Succeeded)
      return
    }

    val token = prefs.token.get()
    if (token == null) {
      update(job, NoToken)
      syncEvents.complete(Failed)
      resetAfterDelay(job)
      return
    }

    log.i { "Sync started" }
    update(job, Syncing)
    when (val result = syncer.sync()) {
      is Success -> {
        if (update(job, Inactive)) syncHistoryHolder.recordSuccess()
        syncEvents.complete(Succeeded)
      }

      ClockDriftError -> {
        // Kept on screen, since every retry fails the same way until the device clock is fixed
        update(job, ClockDrift)
        syncEvents.complete(Failed)
        return
      }

      FileNotFoundError -> {
        // Kept until the user uploads the budget again or keeps it local-only
        update(job, FileNotFound)
        syncEvents.complete(Failed)
        return
      }

      is Failure -> {
        update(job, SyncFailed(result.toString()))
        syncEvents.complete(Failed)
      }
    }
    resetAfterDelay(job)
  }

  private suspend fun resetAfterDelay(job: Job) {
    delay(INACTIVE_DELAY)
    update(job, Inactive)
  }

  // False if the job has been replaced or cancelled, which leaves the state alone
  private fun update(job: Job, state: SyncState): Boolean {
    val before = current.getAndUpdate { if (it.job == job) it.copy(state = state) else it }
    if (before.job != job) return false

    log.d { "Updating state to $state" }
    publishState()
    if (state is Failure) syncHistoryHolder.recordFailure(state)
    return true
  }

  // Checks again after writing, in case another thread changed the state in between
  private fun publishState() {
    do {
      val state = current.value.state
      syncStateHolder.update { state }
    } while (current.value.state != state)
  }

  private data class CurrentSync(val job: Job? = null, val state: SyncState = Inactive)

  private companion object {
    val INACTIVE_DELAY = 2.seconds
  }

  @ContributesTo(BudgetScope::class)
  interface Lifecycle {
    @OnGraphInit fun initBudgetSync(sync: BudgetSyncImpl) = sync.initialize()

    @OnGraphClose fun closeBudgetSync(sync: BudgetSyncImpl) = sync.close()
  }
}

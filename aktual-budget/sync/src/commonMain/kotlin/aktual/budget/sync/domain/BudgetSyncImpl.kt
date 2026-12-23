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
  private val syncJob = MutableStateFlow<Job?>(null)
  private val inactiveJob = MutableStateFlow<Job?>(null)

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
    inactiveJob.replaceWith(null)
    syncJob.replaceWith(scope.launch(start = LAZY) { scheduleSync() })
  }

  override fun cancel() {
    syncJob.replaceWith(null)
    inactiveJob.replaceWith(null)
    update(Inactive)
  }

  fun close() {
    cancel()
    syncHistoryHolder.clear()
  }

  private suspend fun scheduleSync() {
    if (CloudFileId !in budgetMetadata) {
      log.d { "Local-only budget, skipping sync" }
      syncEvents.complete(Succeeded)
      return
    }

    val token = prefs.token.get()
    if (token == null) {
      update(NoToken)
      syncEvents.complete(Failed)
      scheduleInactive()
      return
    }

    log.i { "Sync started" }
    update(Syncing)
    when (val result = syncer.sync()) {
      is Success -> {
        update(Inactive)
        syncHistoryHolder.recordSuccess()
        syncEvents.complete(Succeeded)
      }

      ClockDriftError -> {
        // Kept on screen, since every retry fails the same way until the device clock is fixed
        update(ClockDrift)
        syncEvents.complete(Failed)
        return
      }

      FileNotFoundError -> {
        // Kept until the user uploads the budget again or keeps it local-only
        update(FileNotFound)
        syncEvents.complete(Failed)
        return
      }

      is Failure -> {
        update(SyncFailed(result.toString()))
        syncEvents.complete(Failed)
      }
    }
    scheduleInactive()
  }

  private fun update(state: SyncState) {
    log.d { "Updating state to $state" }
    syncStateHolder.update { state }
    when (state) {
      is Failure -> syncHistoryHolder.recordFailure(state)
      Inactive,
      Syncing -> Unit
    }
  }

  private fun scheduleInactive() {
    val job =
      scope.launch(start = LAZY) {
        delay(INACTIVE_DELAY)
        update(Inactive)
      }
    inactiveJob.replaceWith(job)
  }

  // The new job only starts once it's stored, so a concurrent call always sees it to cancel it
  private fun MutableStateFlow<Job?>.replaceWith(job: Job?) {
    getAndUpdate { job }?.cancel()
    job?.start()
  }

  private companion object {
    val INACTIVE_DELAY = 2.seconds
  }

  @ContributesTo(BudgetScope::class)
  interface Lifecycle {
    @OnGraphInit fun initBudgetSync(sync: BudgetSyncImpl) = sync.initialize()

    @OnGraphClose fun closeBudgetSync(sync: BudgetSyncImpl) = sync.close()
  }
}

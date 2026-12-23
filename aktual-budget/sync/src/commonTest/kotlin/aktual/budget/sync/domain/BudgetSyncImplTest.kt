package aktual.budget.sync.domain

import aktual.budget.db.buildDatabase
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.SyncFailure
import aktual.budget.model.SyncHistory
import aktual.budget.model.SyncState
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.SyncEvents
import aktual.budget.utils.SyncHistoryHolder
import aktual.budget.utils.SyncStateHolder
import aktual.core.model.ForegroundStateHolder
import aktual.core.model.Token
import aktual.di.BudgetCoroutineScope
import aktual.prefs.AppPreferencesImpl
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.inMemoryDriverFactory
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class BudgetSyncImplTest {
  private val syncEvents = SyncEvents()
  private val foregroundState = ForegroundStateHolder()
  private val syncStateHolder = SyncStateHolder()
  private val syncHistoryHolder = SyncHistoryHolder(FixedClock)
  private var onSync: suspend () -> SyncResult = { error("Unused") }

  @Test
  fun `Syncs again when the app comes back to the foreground`() = runTest {
    val controller = controller()

    syncEvents.completed.test {
      controller.initialize()
      assertThat(awaitItem()).isEqualTo(Succeeded)

      foregroundState.update { false }
      runCurrent()
      expectNoEvents()

      foregroundState.update { true }
      runCurrent()
      assertThat(awaitItem()).isEqualTo(Succeeded)
    }
    controller.close()
  }

  @Test
  fun `Records the time of a successful sync`() = runTest {
    onSync = { SyncResult.Success(affectedTables = emptySet()) }
    val controller = controller(SYNCED)

    syncHistoryHolder.test {
      assertThatNextEmissionIsEqualTo(SyncHistory())
      controller.schedule()
      assertThatNextEmissionIsEqualTo(SyncHistory(lastSuccess = NOW))
    }
    controller.close()
  }

  @Test
  fun `Keeps a failure after the state goes back to inactive`() = runTest {
    onSync = { OutOfSyncError }
    val controller = controller(SYNCED)

    val failed = SyncState.SyncFailed(SyncResult.OutOfSyncError.toString())

    syncStateHolder.test {
      assertThatNextEmissionIsEqualTo(Inactive)
      controller.schedule()
      assertThatNextEmissionIsEqualTo(Syncing)
      assertThatNextEmissionIsEqualTo(failed)
      assertThatNextEmissionIsEqualTo(Inactive)
    }

    syncHistoryHolder.test {
      assertThatNextEmissionIsEqualTo(SyncHistory(lastFailure = SyncFailure(failed, NOW)))
    }
    controller.close()
  }

  // The syncer cancels its own job without suspending, so it still returns a result afterwards
  @Test
  fun `Ignores the result of a cancelled sync`() = runTest {
    lateinit var controller: BudgetSyncImpl
    onSync = {
      controller.cancel()
      OutOfSyncError
    }
    controller = controller(SYNCED)

    syncStateHolder.test {
      assertThatNextEmissionIsEqualTo(Inactive)
      controller.schedule()
      assertThatNextEmissionIsEqualTo(Syncing)
      assertThatNextEmissionIsEqualTo(Inactive)
      advanceTimeBy(5.seconds)
      expectNoEvents()
    }
    syncHistoryHolder.test { assertThatNextEmissionIsEqualTo(SyncHistory()) }
    controller.close()
  }

  @Test
  fun `A replaced sync doesn't hide the new one`() = runTest {
    lateinit var controller: BudgetSyncImpl
    var syncs = 0
    onSync = {
      if (syncs++ > 0) awaitCancellation()
      controller.schedule()
      OutOfSyncError
    }
    controller = controller(SYNCED)

    syncStateHolder.test {
      assertThatNextEmissionIsEqualTo(Inactive)
      controller.schedule()
      assertThatNextEmissionIsEqualTo(Syncing)
      advanceTimeBy(5.seconds)
      expectNoEvents()
    }
    assertThat(syncs).isEqualTo(2)
    controller.close()
  }

  @Test
  fun `Clears the history when the budget closes`() = runTest {
    onSync = { OutOfSyncError }
    val controller = controller(SYNCED)

    syncHistoryHolder.test {
      assertThatNextEmissionIsEqualTo(SyncHistory())
      controller.schedule()
      assertThat(awaitItem().lastFailure).isNotNull()
      controller.close()
      assertThatNextEmissionIsEqualTo(SyncHistory())
    }
  }

  // Local-only by default, so each sync completes without reaching the server
  private suspend fun TestScope.controller(metadata: DbMetadata = DbMetadata()): BudgetSyncImpl {
    val driver = inMemoryDriverFactory().create(BudgetId("id"), server = null)
    backgroundScope.coroutineContext.job.invokeOnCompletion { driver.close() }
    val prefs = AppPreferencesImpl(buildPreferences())
    prefs.token.set(Token("abc"))
    return BudgetSyncImpl(
      syncStateHolder = syncStateHolder,
      syncHistoryHolder = syncHistoryHolder,
      syncer = { onSync() },
      scope = BudgetCoroutineScope(backgroundScope),
      prefs = prefs,
      syncDao = SyncDao(buildDatabase(driver), driver, Clock.System),
      budgetMetadata = TestMetadata(metadata),
      syncEvents = syncEvents,
      foregroundState = foregroundState,
    )
  }

  private object FixedClock : Clock {
    override fun now(): Instant = NOW
  }

  @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
  private class TestMetadata(initial: DbMetadata) :
    BudgetLocalPreferences, MutableStateFlow<DbMetadata> by MutableStateFlow(initial)

  private companion object {
    val NOW = Instant.fromEpochSeconds(1_700_000_000)
    val SYNCED = DbMetadata(cloudFileId = BudgetId("id"))
  }
}

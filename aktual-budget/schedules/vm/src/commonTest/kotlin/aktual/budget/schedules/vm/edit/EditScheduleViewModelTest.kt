package aktual.budget.schedules.vm.edit

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.buildDatabase
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.RuleContextDao
import aktual.budget.db.dao.RulesDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.db.dao.SyncDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.BudgetId
import aktual.budget.model.LocalChange
import aktual.budget.model.PayeeId
import aktual.budget.model.RecurConfig
import aktual.budget.model.ScheduleId
import aktual.budget.rules.domain.TransactionRulesLoaderImpl
import aktual.budget.schedules.domain.ScheduleTransactionPosterImpl
import aktual.budget.schedules.domain.SchedulesLoaderImpl
import aktual.budget.transactions.domain.TransactionWriterImpl
import aktual.budget.utils.BudgetSync
import aktual.core.utils.Calendar
import aktual.core.utils.UuidGenerator
import aktual.test.TestBudgetLocalPreferences
import aktual.test.TestBudgetSync
import aktual.test.TestClock
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.inMemoryDriverFactory
import aktual.test.insertSchedule
import aktual.test.runDatabaseTest
import aktual.test.viewModelContext
import app.cash.sqldelight.db.use
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class EditScheduleViewModelTest {
  @Test
  fun `Existing schedule opens editable with no changes`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, ScheduleId("a"))

    viewModel.state.test {
      assertThat(awaitLoaded()).all {
        prop(EditScheduleState.Loaded::isNew).isFalse()
        prop(EditScheduleState.Loaded::hasChanges).isFalse()
        prop(EditScheduleState.Loaded::canSave).isFalse()
      }
    }
  }

  @Test
  fun `Changing a field back to its saved value clears the changes`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, ScheduleId("a"))

    viewModel.state.test {
      awaitLoaded()

      viewModel.setName("Mortgage")
      assertThat(awaitLoaded()).all {
        prop(EditScheduleState.Loaded::hasChanges).isTrue()
        prop(EditScheduleState.Loaded::canSave).isTrue()
      }

      viewModel.setName("Rent")
      assertThat(awaitLoaded()).prop(EditScheduleState.Loaded::hasChanges).isFalse()
    }
  }

  @Test
  fun `Saving an existing schedule emits Saved`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, ScheduleId("a"))
    viewModel.state.test { awaitLoaded() }

    viewModel.events.test {
      viewModel.setName("Mortgage")
      scope.advanceUntilIdle()
      viewModel.save()
      scope.advanceUntilIdle()

      assertThatNextEmissionIsEqualTo(Saved)
    }
  }

  @Test
  fun `New schedule needs a payee and account to save`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    insertSchedule(id = "b", name = "Power", payee = "Energy", account = "Savings")
    val viewModel = createViewModel(scope, scheduleId = null)

    viewModel.state.test {
      assertThat(awaitLoaded()).all {
        prop(EditScheduleState.Loaded::isNew).isTrue()
        prop(EditScheduleState.Loaded::canSave).isFalse()
      }

      viewModel.setPayee(PayeeId("a-payee"))
      assertThat(awaitLoaded()).prop(EditScheduleState.Loaded::canSave).isFalse()

      viewModel.setAccount(AccountId("a-account"))
      assertThat(awaitLoaded()).prop(EditScheduleState.Loaded::canSave).isTrue()
    }
  }

  @Test
  fun `Creating a schedule emits Created`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, scheduleId = null)
    viewModel.state.test { awaitLoaded() }

    viewModel.events.test {
      viewModel.setPayee(PayeeId("a-payee"))
      viewModel.setAccount(AccountId("a-account"))
      scope.advanceUntilIdle()
      viewModel.save()
      scope.advanceUntilIdle()

      assertThatNextEmissionIsEqualTo(Created)
    }
  }

  @Test
  fun `Setting the amount type converts the amount`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, ScheduleId("a"))

    viewModel.state.test {
      awaitLoaded()

      viewModel.setAmountType(Between)
      assertThat(awaitLoaded())
        .prop(EditScheduleState.Loaded::form)
        .prop(ScheduleForm::amount)
        .isEqualTo(ScheduleAmount.Between(Amount(-1_000L), Amount(-1_000L)))
    }
  }

  @Test
  fun `Skipping weekends does nothing for a one-off date`() = runDatabaseTest { scope ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, ScheduleId("a"))

    viewModel.state.test {
      awaitLoaded()

      viewModel.setSkipWeekend(true)
      scope.advanceUntilIdle()
      expectNoEvents()
    }
  }

  @Test
  fun `Skipping weekends updates a recurring date`() = runDatabaseTest { scope ->
    insertSchedule(id = "b", name = "Power", payee = "Energy", account = "Current")
    val viewModel = createViewModel(scope, scheduleId = null)

    viewModel.state.test {
      awaitLoaded()

      viewModel.setSkipWeekend(true)
      assertThat(awaitLoaded()).all {
        prop(EditScheduleState.Loaded::hasChanges).isTrue()
        prop(EditScheduleState.Loaded::form)
          .prop(ScheduleForm::date)
          .isInstanceOf<ScheduleDate.Recurring>()
          .prop(ScheduleDate.Recurring::config)
          .prop(RecurConfig::skipWeekend)
          .isEqualTo(true)
      }
    }
  }

  @Test
  fun `Posting moves the schedule on and undoing puts it back`() = runSyncedTest { scope, sync ->
    insertRecurring()
    val viewModel = createViewModel(scope, ScheduleId("a"), sync)
    scope.advanceUntilIdle()

    viewModel.events.test {
      assertThat(viewModel.state.current()).all {
        prop(EditScheduleState.Loaded::canPost).isTrue()
        prop(EditScheduleState.Loaded::nextDate).isEqualTo(LocalDate(2026, 5, 1))
      }

      viewModel.post(LocalDate(2026, 3, 1))
      scope.advanceUntilIdle()

      val posted = awaitItem() as Posted
      assertThat(posted.name).isEqualTo("Rent")
      assertThat(viewModel.state.current()).all {
        prop(EditScheduleState.Loaded::nextDate).isEqualTo(LocalDate(2026, 6, 1))
        prop(EditScheduleState.Loaded::isWorking).isFalse()
        transform { it.upcomingDates.first() }.isEqualTo(LocalDate(2026, 6, 1))
      }

      viewModel.undoPost(posted)
      scope.advanceUntilIdle()

      assertThat(viewModel.state.current())
        .prop(EditScheduleState.Loaded::nextDate)
        .isEqualTo(LocalDate(2026, 5, 1))
    }
  }

  @Test
  fun `Undoing a post keeps unsaved edits`() = runSyncedTest { scope, sync ->
    insertRecurring()
    val viewModel = createViewModel(scope, ScheduleId("a"), sync)
    scope.advanceUntilIdle()

    viewModel.events.test {
      viewModel.post(TODAY.today())
      scope.advanceUntilIdle()
      val posted = awaitItem() as Posted

      viewModel.setName("Mortgage")
      viewModel.undoPost(posted)
      scope.advanceUntilIdle()

      assertThat(viewModel.state.current()).all {
        prop(EditScheduleState.Loaded::form).prop(ScheduleForm::name).isEqualTo("Mortgage")
        prop(EditScheduleState.Loaded::hasChanges).isTrue()
      }
    }
  }

  @Test
  fun `Posting a one-off schedule completes it`() = runSyncedTest { scope, sync ->
    insertSchedule(id = "a", name = "Rent", payee = "Landlord", account = "Current")
    val viewModel = createViewModel(scope, ScheduleId("a"), sync)
    scope.advanceUntilIdle()

    viewModel.post(TODAY.today())
    scope.advanceUntilIdle()

    assertThat(viewModel.state.current()).all {
      prop(EditScheduleState.Loaded::status).isEqualTo(Completed)
      prop(EditScheduleState.Loaded::canPost).isFalse()
      prop(EditScheduleState.Loaded::upcomingDates).isEmpty()
    }
  }

  @Test
  fun `Unsaved changes stop posting`() = runDatabaseTest { scope ->
    insertRecurring()
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, ScheduleId("a"), sync)
    scope.advanceUntilIdle()

    viewModel.setName("Mortgage")
    scope.advanceUntilIdle()
    assertThat(viewModel.state.current()).prop(EditScheduleState.Loaded::canPost).isFalse()

    viewModel.post(TODAY.today())
    scope.advanceUntilIdle()
    assertThat(sync.changes).isEmpty()
  }

  @Test
  fun `Failed post reports it`() = runDatabaseTest { scope ->
    insertRecurring()
    val viewModel = createViewModel(scope, ScheduleId("a"), FailingSync)
    scope.advanceUntilIdle()

    viewModel.events.test {
      viewModel.post(TODAY.today())
      scope.advanceUntilIdle()

      assertThatNextEmissionIsEqualTo(EditScheduleEvent.PostFailed("Rent"))
    }
  }

  private fun runSyncedTest(action: suspend BudgetDatabase.(TestScope, BudgetSync) -> Unit) =
    runTest {
      val driver = inMemoryDriverFactory().create(BudgetId("abc-123"), server = null)
      driver.use {
        val database = buildDatabase(driver)
        database.action(this, ApplyingSync(SyncDao(database, driver, TestClock(NOW))))
      }
    }

  private suspend fun BudgetDatabase.insertRecurring() =
    insertSchedule(
      id = "a",
      name = "Rent",
      payee = "Landlord",
      account = "Current",
      date =
        """{"start": "2026-05-01", "frequency": "monthly", "interval": 1, "endMode": "never"}""",
      dateOp = "isapprox",
    )

  private suspend fun StateFlow<EditScheduleState>.current(): EditScheduleState.Loaded {
    var loaded: EditScheduleState.Loaded? = null
    test { loaded = awaitLoaded() }
    return loaded ?: error("Not loaded")
  }

  private suspend fun ReceiveTurbine<EditScheduleState>.awaitLoaded(): EditScheduleState.Loaded {
    var state = awaitItem()
    while (state !is Loaded) state = awaitItem()
    return state
  }

  private fun BudgetDatabase.createViewModel(
    scope: TestScope,
    scheduleId: ScheduleId?,
    sync: BudgetSync = TestBudgetSync(),
  ): EditScheduleViewModel {
    val dispatcher = StandardTestDispatcher(scope.testScheduler)
    var nextId = 1
    val uuidGenerator = UuidGenerator { "id-${nextId++}" }
    return EditScheduleViewModel(
      scheduleId = scheduleId,
      scheduleDao = ScheduleDao(this),
      rulesDao = RulesDao(this),
      payeeDao = PayeeDao(this),
      accountDao = AccountDao(this),
      loader =
        SchedulesLoaderImpl(
          scheduleDao = ScheduleDao(this),
          accountDao = AccountDao(this),
          payeeDao = PayeeDao(this),
          preferencesDao = PreferencesDao(this, TestCoroutineContexts(dispatcher)),
          calendar = TODAY,
        ),
      writer =
        ScheduleWriter(
          scheduleDao = ScheduleDao(this),
          budgetSync = sync,
          budgetPrefs = TestBudgetLocalPreferences(),
          uuidGenerator = uuidGenerator,
          calendar = TODAY,
          clock = TestClock(NOW),
        ),
      poster =
        ScheduleTransactionPosterImpl(
          scheduleDao = ScheduleDao(this),
          transactionWriter =
            TransactionWriterImpl(
              budgetSync = sync,
              accountDao = AccountDao(this),
              categoryDao = CategoryDao(this),
              payeeDao = PayeeDao(this),
              transactionDao = TransactionDao(this),
              categoryLearner = {},
              uuidGenerator = uuidGenerator,
              clock = TestClock(NOW),
            ),
          rulesLoader =
            TransactionRulesLoaderImpl(
              rulesDao = RulesDao(this),
              contextDao = RuleContextDao(this),
              uuidGenerator = uuidGenerator,
            ),
          calendar = TODAY,
          uuidGenerator = uuidGenerator,
        ),
      calendar = TODAY,
      viewModelContext = scope.viewModelContext,
    )
  }

  // Applied to the database, as BudgetSyncControllerImpl does
  private class ApplyingSync(private val syncDao: SyncDao) : BudgetSync {
    override suspend fun invoke(changes: List<LocalChange>) {
      syncDao.sendMessages(changes)
    }

    override fun schedule() = Unit
  }

  private object FailingSync : BudgetSync {
    override suspend fun invoke(changes: List<LocalChange>): Unit = error("sync failed")

    override fun schedule() = Unit
  }

  private companion object {
    val TODAY = Calendar { LocalDate(2026, 4, 1) }
    val NOW = Instant.parse("2026-04-01T12:00:00Z")
  }
}

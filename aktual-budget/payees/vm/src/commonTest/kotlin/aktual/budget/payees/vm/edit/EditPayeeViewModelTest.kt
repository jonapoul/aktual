package aktual.budget.payees.vm.edit

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.Payees
import aktual.budget.db.dao.DatabaseTables.PAYEE_LOCATIONS
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.PayeeLocationDao
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.RuleContextDao
import aktual.budget.db.dao.RulesDao
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountId
import aktual.budget.model.LocalChange
import aktual.budget.model.MessageValue
import aktual.budget.model.PayeeId
import aktual.budget.model.PayeeLocationId
import aktual.budget.payees.domain.PayeeLocationsImpl
import aktual.budget.payees.vm.PayeesLoader
import aktual.budget.payees.vm.list.PayeeItem
import aktual.budget.payees.vm.locations.FakeAddressLookup
import aktual.budget.rules.domain.CategoryLearningPrefImpl
import aktual.budget.rules.domain.PayeeRuleCounterImpl
import aktual.core.model.Coordinates
import aktual.di.BudgetCoroutineScope
import aktual.test.TestBudgetSync
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.runDatabaseTest
import aktual.test.standardDispatcher
import aktual.test.viewModelContext
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Test

class EditPayeeViewModelTest {
  @Test
  fun `Loads the payee`() = runDatabaseTest { scope ->
    // given
    PayeeDao(this).insert(TESCO.id, TESCO.name)

    // then
    createViewModel(scope, TESCO.id).state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Editing(TESCO))
    }
  }

  @Test
  fun `A missing payee is a failure`() = runDatabaseTest { scope ->
    createViewModel(scope, PayeeId("missing")).state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Failure(cause = null))
    }
  }

  @Test
  fun `Tracks unsaved changes against the loaded payee`() = runDatabaseTest { scope ->
    // given
    PayeeDao(this).insert(TESCO.id, TESCO.name)
    val viewModel = createViewModel(scope, TESCO.id).awaitLoaded()

    viewModel.hasUnsavedChanges.test {
      assertThatNextEmissionIsEqualTo(false)

      // when
      viewModel.setName("Tesco Extra")
      assertThatNextEmissionIsEqualTo(true)

      viewModel.setName("Tesco")
      assertThatNextEmissionIsEqualTo(false)

      viewModel.setFavorite(true)
      assertThatNextEmissionIsEqualTo(true)

      viewModel.setFavorite(false)
      assertThatNextEmissionIsEqualTo(false)

      viewModel.setLearnCategories(false)
      assertThatNextEmissionIsEqualTo(true)
    }
  }

  @Test
  fun `Warns about another payee's name, ignoring case and transfers`() = runDatabaseTest { scope ->
    // given
    insertAccount(ACCOUNT, name = "Current")
    val payees = PayeeDao(this)
    payees.insert(TESCO.id, TESCO.name)
    payees.insert(PayeeId("argos"), "Argos")
    payees.insert(PayeeId("transfer"), null, transferAccount = AccountId(ACCOUNT))
    val viewModel = createViewModel(scope, TESCO.id).awaitLoaded()

    viewModel.isDuplicateName.test {
      // its own name is fine
      assertThatNextEmissionIsEqualTo(false)

      viewModel.setName(" argos ")
      assertThatNextEmissionIsEqualTo(true)

      viewModel.setName("Current")
      assertThatNextEmissionIsEqualTo(false)
    }
  }

  @Test
  fun `Can't save a blank name`() = runDatabaseTest { scope ->
    // given
    PayeeDao(this).insert(TESCO.id, TESCO.name)
    val viewModel = createViewModel(scope, TESCO.id).awaitLoaded()

    viewModel.canSave.test {
      assertThatNextEmissionIsEqualTo(true)

      viewModel.setName("  ")
      assertThatNextEmissionIsEqualTo(false)
    }
  }

  @Test
  fun `Can't save a transfer payee`() = runDatabaseTest { scope ->
    // given
    insertAccount(ACCOUNT, name = "Current")
    PayeeDao(this).insert(PayeeId("transfer"), null, transferAccount = AccountId(ACCOUNT))
    val viewModel = createViewModel(scope, PayeeId("transfer")).awaitLoaded()

    viewModel.canSave.test { assertThatNextEmissionIsEqualTo(false) }
  }

  @Test
  fun `Saving renames, favourites and stops learning for the payee, then finishes`() =
    runDatabaseTest { scope ->
      // given
      val payees = PayeeDao(this)
      payees.insert(TESCO.id, TESCO.name)
      val sync = TestBudgetSync()
      val viewModel = createViewModel(scope, TESCO.id, sync).awaitLoaded()

      // when
      viewModel.setName(" Tesco Extra ")
      viewModel.setFavorite(true)
      viewModel.setLearnCategories(false)
      viewModel.events.test {
        viewModel.save()
        assertThatNextEmissionIsEqualTo(FinishedSaving)
      }

      // then
      assertThat(payees[TESCO.id]).isNotNull().all {
        prop(Payees::name).isEqualTo("Tesco Extra")
        prop(Payees::favorite).isNotNull().isTrue()
        prop(Payees::learn_categories).isEqualTo(0L)
      }
      assertThat(sync.changes)
        .extracting(LocalChange::column, LocalChange::value)
        .containsExactly(
          "name" to MessageValue.String("Tesco Extra"),
          "favorite" to MessageValue.Number(1),
          "learn_categories" to MessageValue.Number(0),
        )
      assertThat(sync.changes.map(LocalChange::row).distinct()).containsExactly(TESCO.id.value)
    }

  @Test
  fun `Lists the payee's saved locations`() = runDatabaseTest { scope ->
    // given
    PayeeDao(this).insert(TESCO.id, TESCO.name)
    insertLocation("loc", TESCO.id)

    // then
    createViewModel(scope, TESCO.id).locations.test {
      assertThat(awaitItem()).isEmpty()
      assertThat(awaitItem())
        .containsExactly(
          SavedLocation(PayeeLocationId("loc"), HERE, LocalDate(2026, 11, 7)),
        )
    }
  }

  @Test
  fun `Deleting a location tombstones it and offers an undo`() = runDatabaseTest { scope ->
    // given
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, TESCO.id, sync)

    viewModel.events.test {
      // when
      viewModel.deleteLocation(PayeeLocationId("loc"))

      // then
      assertThatNextEmissionIsEqualTo(EditPayeeEvent.LocationDeleted(PayeeLocationId("loc")))
    }
    assertThat(sync.changes)
      .containsExactly(LocalChange(PAYEE_LOCATIONS, "loc", "tombstone", MessageValue.Number(1)))
  }

  @Test
  fun `Restoring a location untombstones it, even after the screen's closed`() =
    runDatabaseTest { scope ->
      // given
      val sync = TestBudgetSync()
      val viewModel = createViewModel(scope, TESCO.id, sync)
      viewModel.viewModelScope.cancel()

      // when
      viewModel.restoreLocation(PayeeLocationId("loc"))
      scope.testScheduler.advanceUntilIdle()

      // then
      assertThat(sync.changes)
        .containsExactly(LocalChange(PAYEE_LOCATIONS, "loc", "tombstone", MessageValue.Number(0)))
    }

  private suspend fun BudgetDatabase.insertLocation(id: String, payee: PayeeId) =
    payeeLocationsQueries.insert(
      id = PayeeLocationId(id),
      payee_id = payee,
      latitude = HERE.latitude,
      longitude = HERE.longitude,
      created_at = Instant.parse("2026-11-07T12:00:00Z"),
      tombstone = false,
    )

  private suspend fun EditPayeeViewModel.awaitLoaded(): EditPayeeViewModel = apply {
    state.test {
      do {
        val item = awaitItem()
      } while (item !is Editing)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun BudgetDatabase.createViewModel(
    scope: TestScope,
    id: PayeeId,
    sync: TestBudgetSync = TestBudgetSync(),
  ): EditPayeeViewModel {
    val payees = PayeeDao(this)
    return EditPayeeViewModel(
      payeeId = id,
      loader = PayeesLoader(payees, PayeeRuleCounterImpl(RulesDao(this), RuleContextDao(this))),
      payeeDao = payees,
      budgetSync = sync,
      payeeLocations =
        PayeeLocationsImpl(
          dao = PayeeLocationDao(this, TestCoroutineContexts(scope.standardDispatcher)),
          budgetSync = sync,
          uuidGenerator = { "location" },
          clock = Clock.System,
        ),
      addressLookup = FakeAddressLookup(),
      budgetScope = BudgetCoroutineScope(scope),
      timeZones = { TimeZone.UTC },
      learning =
        CategoryLearningPrefImpl(
          PreferencesDao(this, TestCoroutineContexts(scope.standardDispatcher)),
          sync,
        ),
      viewModelContext = scope.viewModelContext,
    )
  }

  private suspend fun BudgetDatabase.insertAccount(id: String, name: String) =
    accountsQueries.withoutResult {
      insert(
        id = AccountId(id),
        account_id = null,
        name = name,
        official_name = null,
        bank = null,
        offbudget = false,
        account_sync_source = null,
      )
    }

  private companion object {
    const val ACCOUNT = "account"

    val HERE = Coordinates(51.5074, -0.1278)

    val TESCO =
      PayeeItem(
        id = PayeeId("tesco"),
        name = "Tesco",
        isTransfer = false,
        isFavorite = false,
        learnsCategories = true,
        numTransactions = 0,
        numRules = 0,
        isUnused = true,
      )
  }
}

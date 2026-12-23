package aktual.budget.navrail.vm

import aktual.api.client.BudgetSyncApi
import aktual.api.client.UserAccessApi
import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.UserAccess
import aktual.api.model.sync.EncryptMeta
import aktual.budget.db.BudgetDatabase
import aktual.budget.db.SqlDriverFactory
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.AccountGroupDao
import aktual.budget.db.dao.SyncHistoryDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSyncSource
import aktual.budget.model.AccountSyncState
import aktual.budget.model.Amount
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.DbMetadataKey.Companion.SidebarAccountsOpenState
import aktual.budget.model.SyncResponse
import aktual.budget.model.SyncState
import aktual.budget.model.localChange
import aktual.budget.navrail.vm.SidebarAccountsAction.Search
import aktual.budget.navrail.vm.SidebarAccountsAction.ToggleSection
import aktual.budget.schedules.domain.UnpostedSchedules
import aktual.budget.utils.SyncHistoryHolder
import aktual.budget.utils.SyncStateHolder
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.core.model.PingStateHolder
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.UserId
import aktual.core.nav.BudgetShortcuts
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.prefs.SystemUiPreferences
import aktual.prefs.SystemUiPreferencesImpl
import aktual.test.FakeBudgetFormatPreferences
import aktual.test.TestBudgetLocalPreferences
import aktual.test.TestBudgetSync
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.inMemoryDriverFactory
import aktual.test.runDatabaseTest
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import aktual.users.domain.CurrentUser
import aktual.users.domain.CurrentUserHolder
import aktual.users.domain.OwnershipChanges
import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.datetime.LocalDate
import okio.ByteString
import okio.IOException

class BudgetNavRailViewModelTest {
  private val prefs =
    TestBudgetLocalPreferences(DbMetadata(budgetName = "Household", cloudFileId = BUDGET_ID))
  private val sync = TestBudgetSync()
  private val api = TestBudgetSyncApi()
  private val userAccessApi = TestUserAccessApi()
  private val unpostedSchedules = TestUnpostedSchedules()
  private val newTransactions = FakeNewTransactions()
  private val formatPreferences = FakeBudgetFormatPreferences()
  private val syncStateHolder = SyncStateHolder()
  private val pingStateHolder = PingStateHolder()
  private val currentUser = CurrentUserHolder()
  private val ownershipChanges = OwnershipChanges()
  private val clock = TestClock()
  private val shortcuts = BudgetShortcuts()
  private val syncHistoryHolder = SyncHistoryHolder(clock)

  @Test
  fun `Shortcuts wait to be opened, then go`() = runDatabaseTest { scope ->
    shortcuts.request(AddTransaction)
    val viewModel = viewModel(REMOTE, scope)

    viewModel.shortcut.test {
      assertThatNextEmissionIsEqualTo(AddTransaction)
      viewModel.onShortcutOpened()
      assertThatNextEmissionIsEqualTo(null)
    }
  }

  @Test
  fun `Renaming updates the server, the local name and the sync log`() = runDatabaseTest { scope ->
    val viewModel = viewModel(REMOTE, scope)

    viewModel.headerState.test {
      assertThat(awaitItem().budgetName).isEqualTo("Household")

      viewModel.rename("Renamed")
      assertThat(awaitItem().budgetName).isEqualTo("Renamed")

      assertThat(api.renames).containsExactly(BUDGET_ID to "Renamed")
      assertThat(sync.changes).containsExactly(NAME_CHANGE)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Renaming without a server only changes the local name`() = runDatabaseTest { scope ->
    val viewModel = viewModel(None, scope)

    viewModel.headerState.test {
      assertThat(awaitItem().budgetName).isEqualTo("Household")

      viewModel.rename("Renamed")
      assertThat(awaitItem().budgetName).isEqualTo("Renamed")

      assertThat(api.renames).isEmpty()
      assertThat(sync.changes).containsExactly(NAME_CHANGE)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `API keys can be managed from a password session`() = runDatabaseTest { scope ->
    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem().canManageApiKeys).isTrue()
    }
  }

  @Test
  fun `API keys can't be managed from an API key session`() = runDatabaseTest { scope ->
    val server = REMOTE.copy(token = Token("actual_abc123"))
    viewModel(server, scope).headerState.test {
      assertThat(awaitItem().canManageApiKeys).isFalse()
    }
  }

  @Test
  fun `API keys can't be managed without a server`() = runDatabaseTest { scope ->
    viewModel(None, scope).headerState.test {
      assertThat(awaitItem().canManageApiKeys).isFalse()
    }
  }

  @Test
  fun `Multi-user admins can manage users`() = runDatabaseTest { scope ->
    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem().canManageUsers).isFalse()

      currentUser.update { ADMIN }
      assertThat(awaitItem().canManageUsers).isTrue()

      currentUser.update { ADMIN.copy(role = Basic) }
      assertThat(awaitItem().canManageUsers).isFalse()
    }
  }

  @Test
  fun `Admins logged in with the password can change it`() = runDatabaseTest { scope ->
    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem().canChangePassword).isFalse()

      currentUser.update { ADMIN.copy(loginMethod = Password) }
      assertThat(awaitItem().canChangePassword).isTrue()

      currentUser.update { ADMIN.copy(loginMethod = OpenId) }
      assertThat(awaitItem().canChangePassword).isFalse()
    }
  }

  @Test
  fun `The password can't be changed without a server`() = runDatabaseTest { scope ->
    currentUser.update { ADMIN.copy(loginMethod = Password) }
    viewModel(None, scope).headerState.test {
      assertThat(awaitItem().canChangePassword).isFalse()
    }
  }

  @Test
  fun `Users can't be managed without a server`() = runDatabaseTest { scope ->
    currentUser.update { ADMIN }
    viewModel(None, scope).headerState.test {
      assertThat(awaitItem().canManageUsers).isFalse()
    }
  }

  @Test
  fun `Multi-user admins can manage access without asking the server`() = runDatabaseTest { scope ->
    userAccessApi.listResponse = AdminResponse.Failed(Forbidden)
    currentUser.update { ADMIN }
    viewModel(REMOTE, scope).canManageAccess().test {
      assertThatNextEmissionIsEqualTo(false)
      assertThatNextEmissionIsEqualTo(true)
    }
    assertThat(userAccessApi.listed).isEmpty()
  }

  @Test
  fun `Budget owners can manage access`() = runDatabaseTest { scope ->
    currentUser.update { ADMIN.copy(role = Basic) }
    viewModel(REMOTE, scope).canManageAccess().test {
      assertThatNextEmissionIsEqualTo(false)
      assertThatNextEmissionIsEqualTo(true)
    }
    assertThat(userAccessApi.listed).containsExactly(BUDGET_ID)
  }

  @Test
  fun `Other users can't manage access`() = runDatabaseTest { scope ->
    userAccessApi.listResponse = AdminResponse.Failed(Forbidden)
    currentUser.update { ADMIN.copy(role = Basic) }
    viewModel(REMOTE, scope).canManageAccess().test {
      assertThatNextEmissionIsEqualTo(false)
      scope.advanceUntilIdle()
      expectNoEvents()
    }
    assertThat(userAccessApi.listed).containsExactly(BUDGET_ID)
  }

  @Test
  fun `Giving the budget away asks the server again`() = runDatabaseTest { scope ->
    currentUser.update { ADMIN.copy(role = Basic) }
    viewModel(REMOTE, scope).canManageAccess().test {
      assertThatNextEmissionIsEqualTo(false)
      assertThatNextEmissionIsEqualTo(true)

      userAccessApi.listResponse = AdminResponse.Failed(Forbidden)
      ownershipChanges.onTransferred()
      assertThatNextEmissionIsEqualTo(false)
    }
    assertThat(userAccessApi.listed).containsExactly(BUDGET_ID, BUDGET_ID)
  }

  @Test
  fun `Access can't be managed on single-user servers`() = runDatabaseTest { scope ->
    currentUser.update { ADMIN.copy(isMultiUser = false) }
    viewModel(REMOTE, scope).canManageAccess().test {
      assertThatNextEmissionIsEqualTo(false)
      scope.advanceUntilIdle()
      expectNoEvents()
    }
  }

  @Test
  fun `Access can't be managed for local-only budgets`() = runDatabaseTest { scope ->
    prefs.update { metadata -> metadata - CloudFileId }
    currentUser.update { ADMIN }
    viewModel(REMOTE, scope).canManageAccess().test {
      assertThatNextEmissionIsEqualTo(false)
      scope.advanceUntilIdle()
      expectNoEvents()
    }
  }

  private fun BudgetNavRailViewModel.canManageAccess() =
    headerState.map { it.canManageAccess }.distinctUntilChanged()

  @Test
  fun `Warn when the password needs upgrading`() = runDatabaseTest { scope ->
    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem().passwordNeedsUpgrade).isFalse()

      currentUser.update { ADMIN.copy(passwordNeedsUpgrade = true) }
      assertThat(awaitItem().passwordNeedsUpgrade).isTrue()
    }
  }

  @Test
  fun `Warn about a large sync history once synced`() = runSyncHistoryTest { scope, driver ->
    driver.addMessage(id = 400_001)
    currentUser.update { ADMIN }
    viewModel(REMOTE, scope).syncHistoryIsLarge().test {
      assertThatNextEmissionIsEqualTo(false)

      syncHistoryHolder.recordSuccess()
      assertThatNextEmissionIsEqualTo(true)

      // The next sync failing means the budget may be out of step with the server
      clock.advance()
      syncHistoryHolder.recordFailure(SyncState.SyncFailed("Offline"))
      assertThatNextEmissionIsEqualTo(false)
    }
  }

  @Test
  fun `No warning for a small sync history`() = runSyncHistoryTest { scope, driver ->
    driver.addMessage(id = 400_000)
    currentUser.update { ADMIN }
    syncHistoryHolder.recordSuccess()
    viewModel(REMOTE, scope).syncHistoryIsLarge().test {
      assertThatNextEmissionIsEqualTo(false)
      scope.advanceUntilIdle()
      expectNoEvents()
    }
  }

  @Test
  fun `No sync history warning for users who can't reset sync`() =
    runSyncHistoryTest { scope, driver ->
      driver.addMessage(id = 400_001)
      userAccessApi.listResponse = AdminResponse.Failed(Forbidden)
      currentUser.update { ADMIN.copy(role = Basic) }
      syncHistoryHolder.recordSuccess()
      viewModel(REMOTE, scope).syncHistoryIsLarge().test {
        assertThatNextEmissionIsEqualTo(false)
        scope.advanceUntilIdle()
        expectNoEvents()
      }
    }

  @Test
  fun `Single-user servers warn about a large sync history`() =
    runSyncHistoryTest { scope, driver ->
      driver.addMessage(id = 400_001)
      currentUser.update { ADMIN.copy(role = Basic, isMultiUser = false) }
      syncHistoryHolder.recordSuccess()
      viewModel(REMOTE, scope).syncHistoryIsLarge().test {
        assertThatNextEmissionIsEqualTo(false)
        assertThatNextEmissionIsEqualTo(true)
      }
    }

  @Test
  fun `Resetting sync clears the sync history warning`() = runSyncHistoryTest { scope, driver ->
    driver.addMessage(id = 400_001)
    currentUser.update { ADMIN }
    syncHistoryHolder.recordSuccess()
    viewModel(REMOTE, scope).syncHistoryIsLarge().test {
      assertThatNextEmissionIsEqualTo(false)
      assertThatNextEmissionIsEqualTo(true)

      driver.execute(identifier = null, sql = "DELETE FROM messages_crdt", parameters = 0)
      prefs.update { metadata -> metadata.set(GroupId, "new-group") }
      assertThatNextEmissionIsEqualTo(false)
      clock.advance()
      syncHistoryHolder.recordSuccess()
      scope.advanceUntilIdle()
      expectNoEvents()
    }
  }

  private fun BudgetNavRailViewModel.syncHistoryIsLarge() =
    headerState.map { it.syncHistoryIsLarge }.distinctUntilChanged()

  // Gives the tests the driver, to add messages with ids high enough to count as a large history
  private fun runSyncHistoryTest(action: suspend BudgetDatabase.(TestScope, SqlDriver) -> Unit) {
    lateinit var driver: SqlDriver
    val factory = SqlDriverFactory { id, server ->
      inMemoryDriverFactory().create(id, server).also { driver = it }
    }
    prefs.update { metadata -> metadata.set(GroupId, "group") }
    runDatabaseTest(driverFactory = factory) { scope -> action(scope, driver) }
  }

  private fun SqlDriver.addMessage(id: Long) {
    execute(
      identifier = null,
      sql =
        "INSERT INTO messages_crdt (id, timestamp, dataset, row, column, value) " +
          "VALUES ($id, '2026-01-01T00:00:00.000Z-0000-0123456789abcdef', 'prefs', 'r', 'c', 'S:x')",
      parameters = 0,
    )
  }

  private class TestClock : Clock {
    private var now = Instant.parse("2026-01-01T00:00:00Z")

    override fun now() = now

    fun advance() {
      now += 1.minutes
    }
  }

  @Test
  fun `The name is kept if the server rejects the rename`() = runDatabaseTest { scope ->
    api.failure = IOException("Offline")
    val viewModel = viewModel(REMOTE, scope)

    viewModel.headerState.test {
      assertThat(awaitItem().budgetName).isEqualTo("Household")

      viewModel.rename("Renamed")
      expectNoEvents()

      assertThat(sync.changes).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Accounts are grouped with their balances`() = runDatabaseTest { scope ->
    insertAccount("on")
    insertAccount("off", offBudget = true)
    insertAccount("closed")
    accountsQueries.withoutResult { closeAccount(AccountId("closed")) }
    val transactions = TransactionDao(this)
    transactions.insert("t1", "on", "cat", "payee", DATE, amount = 10.0)
    transactions.insert("t2", "closed", "cat", "payee", DATE, amount = 3.0)
    val viewModel = viewModel(None, scope)

    viewModel.accounts.test {
      assertThat(awaitLoaded())
        .isEqualTo(
          DrawerAccounts(
            onBudget = section(account("on", 10.0)),
            offBudget = section(account("off", 0.0)),
            closed = section(account("closed", 3.0)),
          ),
        )

      transactions.insert("t3", "off", "cat", "payee", DATE, amount = -25.0)
      assertThat(awaitItem().accounts).all {
        prop(DrawerAccounts::offBudget).isEqualTo(section(account("off", -25.0)))
        prop(DrawerAccounts::total).isEqualTo(Amount(-15.0))
      }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Linked accounts carry their sync state`() = runDatabaseTest { scope ->
    insertAccount("unlinked")
    insertAccount("linked", syncSource = SimpleFin)
    val viewModel = viewModel(None, scope)

    viewModel.accounts.test {
      assertThat(awaitLoaded().onBudget.accounts.map { it.name to it.syncState })
        .containsExactly(
          "linked" to AccountSyncState.Ok(lastSync = null),
          "unlinked" to AccountSyncState.NotLinked,
        )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Accounts carry their new transaction counts`() = runDatabaseTest { scope ->
    insertAccount("a")
    insertAccount("b")
    val viewModel = viewModel(None, scope)

    viewModel.accounts.test {
      assertThat(awaitLoaded().onBudget.accounts.map { it.newTransactions }).containsExactly(0, 0)

      newTransactions.counts.update { mapOf(AccountId("b") to 2) }
      assertThat(awaitItem().accounts.onBudget.accounts.map { it.name to it.newTransactions })
        .containsExactly("a" to 0, "b" to 2)

      newTransactions.markSeen(AccountId("b"))
      assertThat(awaitItem().accounts.onBudget.accounts.map { it.newTransactions })
        .containsExactly(0, 0)
    }
  }

  @Test
  fun `Sections start open apart from closed accounts`() = runDatabaseTest { scope ->
    insertAccount("a")
    viewModel(None, scope).accounts.test {
      assertThat(awaitLoadedState()).all {
        transform { it.isOpen(OnBudgetAccounts) }.isTrue()
        transform { it.isOpen(OffBudgetAccounts) }.isTrue()
        transform { it.isOpen(ClosedAccounts) }.isFalse()
        prop(SidebarAccountsState::allOpen).isTrue()
      }
    }
  }

  @Test
  fun `Toggling a section saves it to the budget's local prefs`() = runDatabaseTest { scope ->
    insertAccount("a")
    val viewModel = viewModel(None, scope)

    viewModel.accounts.test {
      awaitLoaded()

      viewModel.onAccountsAction(ToggleSection(OnBudgetAccounts))
      assertThat(awaitItem()).all {
        transform { it.isOpen(OnBudgetAccounts) }.isFalse()
        prop(SidebarAccountsState::allOpen).isFalse()
      }
      assertThat(prefs[SidebarAccountsOpenState]).isEqualTo(mapOf("onbudget" to false))

      viewModel.onAccountsAction(ToggleSection(ClosedAccounts))
      assertThat(awaitItem().isOpen(ClosedAccounts)).isTrue()
      assertThat(prefs[SidebarAccountsOpenState])
        .isEqualTo(mapOf("onbudget" to false, "closed" to true))
    }
  }

  @Test
  fun `Toggling all sections opens them all when any is collapsed`() = runDatabaseTest { scope ->
    insertAccount("a")
    val viewModel = viewModel(None, scope)

    viewModel.accounts.test {
      awaitLoaded()

      viewModel.onAccountsAction(ToggleAllSections)
      assertThat(awaitItem()).all {
        transform { it.isOpen(OnBudgetAccounts) }.isFalse()
        transform { it.isOpen(OffBudgetAccounts) }.isFalse()
      }

      viewModel.onAccountsAction(ToggleSection(OnBudgetAccounts))
      skipItems(1)
      viewModel.onAccountsAction(ToggleAllSections)
      assertThat(awaitItem()).all {
        prop(SidebarAccountsState::allOpen).isTrue()
        // Not part of expand/collapse all
        transform { it.isOpen(ClosedAccounts) }.isFalse()
      }
    }
  }

  @Test
  fun `Searching filters accounts and opens every section`() = runDatabaseTest { scope ->
    insertAccount("Current")
    insertAccount("Savings")
    val viewModel = viewModel(None, scope)

    viewModel.accounts.test {
      awaitLoaded()
      viewModel.onAccountsAction(ToggleSection(OnBudgetAccounts))
      skipItems(1)

      viewModel.onAccountsAction(Search(""))
      assertThat(awaitItem()).all {
        prop(SidebarAccountsState::search).isEqualTo("")
        prop(SidebarAccountsState::isSearching).isFalse()
      }

      viewModel.onAccountsAction(Search("sav"))
      assertThat(awaitItem()).all {
        transform { it.accounts.onBudget.accounts.map(DrawerAccount::name) }
          .containsExactly("Savings")
        transform { it.isOpen(OnBudgetAccounts) }.isTrue()
        // Totals still cover the whole section
        transform { it.accounts.onBudget.accountCount }.isEqualTo(2)
      }

      viewModel.onAccountsAction(Search(null))
      assertThat(awaitItem()).all {
        transform { it.accounts.onBudget.accounts.size }.isEqualTo(2)
        transform { it.isOpen(OnBudgetAccounts) }.isFalse()
      }
    }
  }

  @Test
  fun `Sync status follows the server and sync state`() = runDatabaseTest { scope ->
    viewModel(None, scope).headerState.test {
      assertThat(awaitItem().syncStatus).isEqualTo(Demo)
    }

    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem().syncStatus).isEqualTo(Synced)

      syncStateHolder.update { Syncing }
      assertThat(awaitItem().syncStatus).isEqualTo(Syncing)

      syncStateHolder.update { ClockDrift }
      assertThat(awaitItem().syncStatus).isEqualTo(SyncError)
    }
  }

  @Test
  fun `Losing the server shows as disconnected unless syncing`() = runDatabaseTest { scope ->
    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem().syncStatus).isEqualTo(Synced)

      pingStateHolder.update { Failure }
      assertThat(awaitItem().syncStatus).isEqualTo(Disconnected)

      syncStateHolder.update { Syncing }
      assertThat(awaitItem().syncStatus).isEqualTo(Syncing)

      syncStateHolder.update { Inactive }
      assertThat(awaitItem().syncStatus).isEqualTo(Disconnected)

      pingStateHolder.update { Success }
      assertThat(awaitItem().syncStatus).isEqualTo(Synced)
    }
  }

  @Test
  fun `Budget without a cloud file is local-only even with a server`() = runDatabaseTest { scope ->
    prefs.update { metadata -> metadata - CloudFileId }

    viewModel(REMOTE, scope).headerState.test {
      assertThat(awaitItem()).all {
        prop(DrawerHeaderState::syncStatus).isEqualTo(LocalOnly)
        prop(DrawerHeaderState::canManageApiKeys).isFalse()
        prop(DrawerHeaderState::canUpload).isTrue()
      }
    }
  }

  @Test
  fun `Only local-only budgets with a server can be uploaded`() = runDatabaseTest { scope ->
    viewModel(REMOTE, scope).headerState.test { assertThat(awaitItem().canUpload).isFalse() }

    prefs.update { metadata -> metadata - CloudFileId }
    viewModel(None, scope).headerState.test { assertThat(awaitItem().canUpload).isFalse() }
  }

  private suspend fun ReceiveTurbine<SidebarAccountsState>.awaitLoadedState():
    SidebarAccountsState {
    var item = awaitItem()
    while (item.accounts == DrawerAccounts()) item = awaitItem()
    return item
  }

  private suspend fun ReceiveTurbine<SidebarAccountsState>.awaitLoaded(): DrawerAccounts =
    awaitLoadedState().accounts

  private fun account(id: String, balance: Double) =
    DrawerAccount(AccountId(id), name = id, balance = Amount(balance))

  private fun section(vararg accounts: DrawerAccount) =
    DrawerAccountSection(
      persistentListOf(DrawerAccountBucket(group = null, persistentListOf(*accounts))),
    )

  private suspend fun BudgetDatabase.insertAccount(
    id: String,
    offBudget: Boolean = false,
    syncSource: AccountSyncSource? = null,
  ) = accountsQueries.withoutResult {
    insert(
      id = AccountId(id),
      account_id = syncSource?.let { "remote-$id" },
      name = id,
      official_name = null,
      bank = null,
      offbudget = offBudget,
      account_sync_source = syncSource,
    )
  }

  @Test
  fun `Privacy mode is saved to the budget's synced prefs`() = runDatabaseTest { scope ->
    val viewModel = viewModel(None, scope)

    formatPreferences.isPrivacyEnabled.asFlow().test {
      assertThatNextEmissionIsEqualTo(false)

      viewModel.setPrivacyMode(isEnabled = true)
      assertThatNextEmissionIsEqualTo(true)

      viewModel.setPrivacyMode(isEnabled = false)
      assertThatNextEmissionIsEqualTo(false)
    }
  }

  @Test
  fun `Start tab follows the stored preference`() = runDatabaseTest { scope ->
    val systemUiPreferences =
      SystemUiPreferencesImpl(scope.buildPreferences(scope.unconfinedDispatcher))
    systemUiPreferences.startTab.set(Schedules)
    val viewModel = viewModel(None, scope, systemUiPreferences)

    viewModel.startTab.filterNotNull().test {
      assertThatNextEmissionIsEqualTo(Schedules)

      systemUiPreferences.startTab.set(Budget)
      assertThatNextEmissionIsEqualTo(Budget)
    }
  }

  @Test
  fun `Pinning the sidebar saves the preference`() = runDatabaseTest { scope ->
    val appPreferences = AppPreferencesImpl(scope.buildPreferences(scope.unconfinedDispatcher))
    val viewModel = viewModel(None, scope, appPreferences = appPreferences)

    viewModel.pinSidebar.test {
      assertThatNextEmissionIsEqualTo(null)

      viewModel.setPinSidebar(isPinned = true)
      assertThatNextEmissionIsEqualTo(true)
      assertThat(appPreferences.pinSidebar.get()).isEqualTo(true)

      viewModel.setPinSidebar(isPinned = false)
      assertThatNextEmissionIsEqualTo(false)
    }
  }

  private fun BudgetDatabase.viewModel(
    server: BudgetServer,
    scope: TestScope,
    systemUiPreferences: SystemUiPreferences =
      SystemUiPreferencesImpl(scope.buildPreferences(scope.unconfinedDispatcher)),
    appPreferences: AppPreferences =
      AppPreferencesImpl(scope.buildPreferences(scope.unconfinedDispatcher)),
  ) =
    BudgetNavRailViewModel(
      contributors = emptySet(),
      localPreferences = prefs,
      renamer = BudgetRenamer(prefs, server, api, sync),
      headerLoader =
        DrawerHeaderLoader(
          localPreferences = prefs,
          server = server,
          userAccessApi = userAccessApi,
          syncStateHolder = syncStateHolder,
          currentUser = currentUser,
          ownershipChanges = ownershipChanges,
          syncHistoryHolder = syncHistoryHolder,
          syncHistoryDao = SyncHistoryDao(this),
          pingStateHolder = pingStateHolder,
        ),
      accountsLoader =
        DrawerAccountsLoader(AccountDao(this), AccountGroupDao(this), newTransactions),
      formatPreferences = formatPreferences,
      unpostedSchedules = unpostedSchedules,
      systemUiPreferences = systemUiPreferences,
      appPreferences = appPreferences,
      shortcuts = shortcuts,
      viewModelContext = scope.viewModelContext,
    )

  private class TestUnpostedSchedules : UnpostedSchedules {
    override val hasUnposted = MutableStateFlow(false)

    override fun post() = Unit

    override fun dismiss() = Unit
  }

  private class TestBudgetSyncApi : BudgetSyncApi {
    val renames = mutableListOf<Pair<BudgetId, String>>()
    var failure: Exception? = null

    override suspend fun syncBudget(requestBody: ByteString): SyncResponse = error("Unused")

    override suspend fun renameBudget(id: BudgetId, name: String) {
      failure?.let { throw it }
      renames += id to name
    }

    override suspend fun uploadBudget(
      id: BudgetId,
      name: String,
      groupId: String?,
      zip: ByteArray,
      meta: EncryptMeta?,
    ): String = error("Unused")

    override suspend fun fetchKeyId(id: BudgetId): KeyId = error("Unused")

    override suspend fun resetBudget(id: BudgetId) = error("Unused")
  }

  private class TestUserAccessApi : UserAccessApi {
    var listResponse: AdminResponse<List<UserAccess>> = AdminResponse.Success(emptyList())
    val listed = mutableListOf<BudgetId>()

    override suspend fun list(budgetId: BudgetId): AdminResponse<List<UserAccess>> {
      listed += budgetId
      return listResponse
    }

    override suspend fun users(budgetId: BudgetId): AdminResponse<List<AccessUser>> =
      error("Unused")

    override suspend fun grant(budgetId: BudgetId, userId: UserId) = error("Unused")

    override suspend fun revoke(budgetId: BudgetId, userIds: List<UserId>) = error("Unused")

    override suspend fun transferOwnership(budgetId: BudgetId, newOwner: UserId) = error("Unused")
  }

  private companion object {
    val ADMIN =
      CurrentUser(
        userId = UserId("user-1"),
        userName = "alice",
        displayName = null,
        role = Admin,
        isMultiUser = true,
        loginMethod = OpenId,
      )
    val DATE = LocalDate(2026, 1, 1)
    val BUDGET_ID = BudgetId("b328186c-c919-4333-959b-04e676c1ee46")
    val REMOTE = BudgetServer.Remote(ServerUrl(Https, "test.server.com"), Token("abc-123"))
    val NAME_CHANGE =
      localChange(
        dataset = "prefs",
        row = "budgetName",
        column = "value",
        value = "Renamed",
      )
  }
}

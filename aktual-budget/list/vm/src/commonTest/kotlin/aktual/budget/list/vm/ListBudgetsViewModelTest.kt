package aktual.budget.list.vm

import aktual.api.client.SyncApi
import aktual.api.model.sync.DeleteUserFileRequest
import aktual.api.model.sync.DeleteUserFileResponse
import aktual.api.model.sync.ListUserFilesResponse
import aktual.api.model.sync.UserFile
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.directoryId
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetUploader
import aktual.budget.utils.UploadResult
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.UserId
import aktual.core.utils.UuidGenerator
import aktual.di.AktualGraph
import aktual.di.BudgetGraph
import aktual.di.RunLevelController
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.TemporaryFolder
import aktual.test.TestCoroutineContexts
import aktual.test.buildPreferences
import aktual.test.standardDispatcher
import aktual.test.testBudgetFiles
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import aktual.users.domain.CurrentUser
import aktual.users.domain.CurrentUserHolder
import androidx.lifecycle.viewModelScope
import app.cash.burst.InterceptTest
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import app.cash.turbine.turbineScope
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlin.test.Test
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class ListBudgetsViewModelTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private lateinit var files: BudgetFiles
  private lateinit var preferences: AppPreferences
  private val syncApi = mockk<SyncApi>()
  private var userFiles = emptyList<UserFile>()
  private var uploadResult: UploadResult = Success
  private var uploads = 0
  private val opened = mutableListOf<BudgetId>()
  private val currentUser = CurrentUserHolder()

  private val graph =
    mockk<BudgetGraph> {
      every { uploader } returns BudgetUploader { uploadResult.also { uploads++ } }
    }

  private var loggedOut = false

  private val runLevels =
    object : RunLevelController {
      override fun onBudget(id: BudgetId, metadata: DbMetadata): BudgetGraph {
        opened += id
        return graph
      }

      override fun init(graphs: List<AktualGraph>) = error("Unused")

      override fun onServerChosen(url: ServerUrl) = error("Unused")

      override fun onLoggedIn(token: Token) = error("Unused")

      override fun onOfflineBudget(id: BudgetId, metadata: DbMetadata) = error("Unused")

      override fun onBudgetClosed() = error("Unused")

      override fun onLoggedOut() {
        loggedOut = true
      }

      override fun onServerCleared() = error("Unused")

      override fun close() = error("Unused")
    }

  private fun runVmTest(action: suspend TestScope.(ListBudgetsViewModel) -> Unit) = runTest {
    files = testBudgetFiles(temporaryFolder)
    preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    coEvery { syncApi.fetchUserFiles(any()) } answers { ListUserFilesResponse.Success(userFiles) }
    coEvery { syncApi.delete(any()) } returns DeleteUserFileResponse.Success("ok")

    val viewModel = viewModel()
    try {
      action(viewModel)
    } finally {
      // Stops the reconcile loop
      viewModel.viewModelScope.cancel()
    }
  }

  @Test
  fun `Only multi-user admins can manage users`() = runVmTest { viewModel ->
    viewModel.canManageUsers.test {
      assertThat(awaitItem()).isFalse()

      currentUser.update { ADMIN }
      assertThat(awaitItem()).isTrue()

      currentUser.update { ADMIN.copy(role = Basic) }
      assertThat(awaitItem()).isFalse()

      currentUser.update { ADMIN.copy(isMultiUser = false) }
      expectNoEvents()
    }
  }

  @Test
  fun `Only admins logged in with the password can change it`() = runVmTest { viewModel ->
    viewModel.canChangePassword.test {
      assertThat(awaitItem()).isFalse()

      currentUser.update { ADMIN.copy(loginMethod = Password) }
      assertThat(awaitItem()).isTrue()

      currentUser.update { ADMIN.copy(loginMethod = Password, role = Basic) }
      assertThat(awaitItem()).isFalse()

      currentUser.update { ADMIN.copy(loginMethod = OpenId) }
      expectNoEvents()
    }
  }

  @Test
  fun `Only expose the current user on multi-user servers`() = runVmTest { viewModel ->
    viewModel.currentUserId.test {
      assertThat(awaitItem()).isNull()

      currentUser.update { ADMIN }
      assertThat(awaitItem()).isEqualTo(UserId("user-1"))

      currentUser.update { ADMIN.copy(isMultiUser = false) }
      assertThat(awaitItem()).isNull()
    }
  }

  @Test
  fun `Warn when the password needs upgrading`() = runVmTest { viewModel ->
    viewModel.passwordNeedsUpgrade.test {
      assertThat(awaitItem()).isFalse()

      currentUser.update { ADMIN.copy(passwordNeedsUpgrade = true) }
      assertThat(awaitItem()).isTrue()
    }
  }

  @Test
  fun `Sign out keeps the server`() = runVmTest { viewModel ->
    preferences.token.set(TOKEN)

    viewModel.event.test {
      viewModel.signOut()
      assertThat(awaitItem()).isEqualTo(SignOut)
    }

    assertThat(preferences.token.get()).isNull()
    assertThat(loggedOut).isTrue()
  }

  @Test
  fun `Create a local-only budget without uploading`() = runVmTest { viewModel ->
    viewModel.event.test {
      viewModel.createBudget("Household", syncWithServer = false)
      runCurrent()
      assertThat(awaitItem()).isEqualTo(NavToBudget)
    }

    assertThat(uploads).isEqualTo(0)
    assertThat(opened).containsExactly(NEW_ID)
  }

  @Test
  fun `Upload a synced budget before opening it`() = runVmTest { viewModel ->
    viewModel.event.test {
      viewModel.createBudget("Household", syncWithServer = true)
      runCurrent()
      assertThat(awaitItem()).isEqualTo(NavToBudget)
    }

    assertThat(uploads).isEqualTo(1)
    assertThat(opened).containsExactly(NEW_ID)
  }

  @Test
  fun `Tell the user about a failed upload before opening the budget`() = runVmTest { viewModel ->
    uploadResult = Unreachable

    turbineScope {
      val events = viewModel.event.testIn(backgroundScope)
      val states = viewModel.createState.testIn(backgroundScope)
      assertThat(states.awaitItem()).isEqualTo(Idle)

      viewModel.createBudget("Household", syncWithServer = true)
      runCurrent()
      assertThat(states.awaitItem()).isEqualTo(Creating)
      assertThat(states.awaitItem())
        .isEqualTo(CreateBudgetState.UploadFailed(NEW_ID, UploadResult.Unreachable))
      events.expectNoEvents()

      viewModel.openCreatedBudget()
      runCurrent()
      assertThat(states.awaitItem()).isEqualTo(Idle)
      assertThat(events.awaitItem()).isEqualTo(NavToBudget)
    }

    assertThat(preferences.lastOpenedBudgetId.get()).isEqualTo(NEW_ID)
  }

  @Test
  fun `Open an uploaded budget from its own directory`() = runVmTest { viewModel ->
    seedUploaded()

    viewModel.event.test {
      viewModel.openBudget(synced())
      runCurrent()
      assertThat(awaitItem()).isEqualTo(NavToBudget)
    }

    assertThat(opened).containsExactly(LOCAL_ID)
  }

  @Test
  fun `Encrypted budget without a key downloads by cloud file ID`() = runVmTest { viewModel ->
    seedUploaded()

    viewModel.event.test {
      viewModel.openBudget(synced(encryptKeyId = "key"))
      runCurrent()
      assertThat(awaitItem()).isEqualTo(ListBudgetsEvent.ShowSyncSheet(CLOUD_ID, "Household"))
    }

    assertThat(opened).isEmpty()
  }

  @Test
  fun `Delete the local copy of an uploaded budget`() = runVmTest { viewModel ->
    seedUploaded()

    viewModel.state.test {
      assertThat(awaitSuccess()).containsExactly(synced())

      // What the delete dialog passes
      viewModel.deleteLocal(synced().directoryId)
      runCurrent()
      assertThat(awaitSuccess()).containsExactly(remote())
    }
  }

  @Test
  fun `Delete an uploaded budget from the server and its own directory`() = runVmTest { viewModel ->
    seedUploaded()

    viewModel.deleteRemote(synced())
    runCurrent()

    assertThat(files.listAllDirectories()).isEmpty()
    coVerify { syncApi.delete(DeleteUserFileRequest(CLOUD_ID, TOKEN)) }
  }

  @Test
  fun `Show the last opened budget in its own card`() = runVmTest { viewModel ->
    seedUploaded()
    seedLocal()
    preferences.lastOpenedBudgetId.set(LOCAL_ID)

    viewModel.state.test {
      val state = awaitSuccessState { it.lastOpened != null }
      assertThat(state.lastOpened).isEqualTo(synced())
      assertThat(state.onDevice).containsExactly(local())
      assertThat(state.onServer).isEmpty()
    }
  }

  @Test
  fun `Filter both sections by the query and hide the last opened card`() = runVmTest { viewModel ->
    seedUploaded()
    seedLocal()
    preferences.lastOpenedBudgetId.set(LOCAL_ID)

    viewModel.state.test {
      awaitSuccessState { it.lastOpened != null }

      viewModel.setQuery(" HOLI ")
      val state = awaitSuccessState { it.query.isNotEmpty() }
      assertThat(state.query).isEqualTo("HOLI")
      assertThat(state.lastOpened).isNull()
      assertThat(state.onDevice).containsExactly(local())
    }
  }

  @Test
  fun `Show local budgets as offline when the server can't be reached`() = runVmTest { viewModel ->
    coEvery { syncApi.fetchUserFiles(any()) } throws IOException("offline")
    seedLocal()
    viewModel.retry()

    viewModel.state.test {
      val state = awaitSuccessState { it.isOffline }
      assertThat(state.onDevice).containsExactly(local())
    }
  }

  @Test
  fun `Redownload a detached budget`() = runVmTest { viewModel ->
    seedUploaded(localGroupId = "old-group")

    viewModel.event.test {
      viewModel.redownload(detached())
      runCurrent()
      assertThat(awaitItem()).isEqualTo(ListBudgetsEvent.ShowSyncSheet(CLOUD_ID, "Household"))
    }

    assertThat(files.listAllDirectories()).isEmpty()
  }

  private fun seedLocal() {
    files.writeMetadata(OTHER_ID, server = null, DbMetadata(budgetName = "Holiday"))
  }

  private fun seedUploaded(localGroupId: String = GROUP_ID) {
    files.writeMetadata(
      LOCAL_ID,
      server = null,
      DbMetadata(budgetName = "Household", cloudFileId = CLOUD_ID, groupId = localGroupId),
    )
    userFiles =
      listOf(UserFile(deleted = 0, fileId = CLOUD_ID, groupId = GROUP_ID, name = "Household"))
  }

  private fun synced(encryptKeyId: String? = null) =
    Budget.Synced(
      name = "Household",
      hasKey = false,
      encryptKeyId = encryptKeyId,
      cloudFileId = CLOUD_ID,
      groupId = GROUP_ID,
      owner = null,
      localId = LOCAL_ID,
    )

  private fun detached() =
    Budget.Detached(
      name = "Household",
      hasKey = false,
      encryptKeyId = null,
      cloudFileId = CLOUD_ID,
      groupId = GROUP_ID,
      owner = null,
      localId = LOCAL_ID,
    )

  private fun local() =
    Budget.Local(id = OTHER_ID, name = "Holiday", hasKey = false, encryptKeyId = null)

  private fun remote() =
    Budget.Remote(
      name = "Household",
      hasKey = false,
      encryptKeyId = null,
      cloudFileId = CLOUD_ID,
      groupId = GROUP_ID,
      owner = null,
    )

  private suspend fun ReceiveTurbine<ListBudgetsState>.awaitSuccess(): List<Budget> {
    while (true) {
      val item = awaitItem()
      if (item is Success) return item.budgets
    }
  }

  private suspend fun ReceiveTurbine<ListBudgetsState>.awaitSuccessState(
    predicate: (ListBudgetsState.Success) -> Boolean,
  ): ListBudgetsState.Success {
    while (true) {
      val item = awaitItem()
      if (item is Success && predicate(item)) return item
    }
  }

  private fun TestScope.viewModel(): ListBudgetsViewModel {
    val contexts = TestCoroutineContexts(standardDispatcher)
    val uuids = UuidGenerator { "0123456789" }
    return ListBudgetsViewModel(
      token = TOKEN,
      preferences = preferences,
      budgetListFetcher = BudgetListFetcher(syncApi, contexts),
      reconciler =
        BudgetReconciler(
          server = SERVER_URL,
          files = files,
          keyPreferences = mockk { coEvery { contains(any()) } returns false },
          contexts = contexts,
          accessChecker = BudgetAccessChecker(TOKEN, syncApi, contexts),
          runLevelState = mockk { every { get(BudgetGraph::class) } returns null },
        ),
      runLevels = runLevels,
      opener =
        BudgetOpener(
          server = SERVER_URL,
          files = files,
          contexts = contexts,
          runLevels = runLevels,
          zipImporter = ZipBudgetImporter(mockk(), files, uuids, contexts),
          budgetCreator = { _, name -> DbMetadata(budgetName = name) },
          uuids = uuids,
        ),
      deleter = BudgetDeleter(TOKEN, SERVER_URL, preferences, files, contexts, syncApi),
      currentUser = currentUser,
      viewModelContext = viewModelContext,
    )
  }

  private companion object {
    val TOKEN = Token("token")
    val SERVER_URL = ServerUrl(Https, "test.server.com")
    val ADMIN =
      CurrentUser(
        userId = UserId("user-1"),
        userName = "alice",
        displayName = null,
        role = Admin,
        isMultiUser = true,
        loginMethod = OpenId,
      )
    val NEW_ID = BudgetId("Household-0123456")
    val LOCAL_ID = BudgetId("Household-abcdefg")
    val OTHER_ID = BudgetId("Holiday-abcdefg")
    val CLOUD_ID = BudgetId("0f8b1c2e-3d4a-4b5c-9e6f-0a1b2c3d4e5f")
    const val GROUP_ID = "group"
  }
}

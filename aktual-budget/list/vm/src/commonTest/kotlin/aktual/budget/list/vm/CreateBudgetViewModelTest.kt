package aktual.budget.list.vm

import aktual.api.client.SyncApi
import aktual.api.model.sync.ListUserFilesResponse
import aktual.api.model.sync.UserFile
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetCreator
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetSetup
import aktual.budget.utils.BudgetUploader
import aktual.budget.utils.UploadResult
import aktual.core.model.ServerUrl
import aktual.core.model.Token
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
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import app.cash.turbine.turbineScope
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class CreateBudgetViewModelTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private lateinit var files: BudgetFiles
  private lateinit var preferences: AppPreferences
  private val syncApi = mockk<SyncApi>()
  private var uploadResult: UploadResult = Success
  private var uploads = 0
  private val created = mutableListOf<BudgetSetup>()
  private val opened = mutableListOf<BudgetId>()
  private var creator = BudgetCreator { _, setup ->
    created += setup
    DbMetadata(budgetName = setup.name)
  }

  private val graph =
    mockk<BudgetGraph> {
      every { uploader } returns BudgetUploader { uploadResult.also { uploads++ } }
    }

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

      override fun onLoggedOut() = error("Unused")

      override fun onServerCleared() = error("Unused")

      override fun close() = error("Unused")
    }

  private fun runVmTest(action: suspend TestScope.(CreateBudgetViewModel) -> Unit) = runTest {
    files = testBudgetFiles(temporaryFolder)
    preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    coEvery { syncApi.fetchUserFiles(any()) } returns ListUserFilesResponse.Success(emptyList())
    action(viewModel())
  }

  @Test
  fun `Keep a budget on this device without uploading`() = runVmTest { viewModel ->
    viewModel.created.test {
      viewModel.setForm(FORM.copy(syncWithServer = false))
      viewModel.create(" Household ")
      runCurrent()
      awaitItem()
    }

    assertThat(uploads).isEqualTo(0)
    assertThat(created).containsExactly(SETUP.copy(isLocalOnly = true))
    assertThat(opened).containsExactly(NEW_ID)
  }

  @Test
  fun `Upload a synced budget before opening it`() = runVmTest { viewModel ->
    assertThat(viewModel.form.value.syncWithServer).isTrue()

    viewModel.created.test {
      viewModel.setForm(FORM)
      viewModel.create("Household")
      runCurrent()
      awaitItem()
    }

    assertThat(uploads).isEqualTo(1)
    assertThat(created).containsExactly(SETUP)
    assertThat(opened).containsExactly(NEW_ID)
    assertThat(preferences.lastOpenedBudgetId.get()).isEqualTo(NEW_ID)
  }

  @Test
  fun `Tell the user about a failed upload before opening the budget`() = runVmTest { viewModel ->
    uploadResult = Unreachable

    turbineScope {
      val events = viewModel.created.testIn(backgroundScope)
      val states = viewModel.state.testIn(backgroundScope)
      assertThat(states.awaitItem()).isEqualTo(Idle)

      viewModel.create("Household")
      runCurrent()
      assertThat(states.awaitItem()).isEqualTo(Creating)
      assertThat(states.awaitItem())
        .isEqualTo(CreateBudgetState.UploadFailed(NEW_ID, UploadResult.Unreachable))
      events.expectNoEvents()

      viewModel.openCreatedBudget()
      runCurrent()
      events.awaitItem()
    }

    assertThat(preferences.lastOpenedBudgetId.get()).isEqualTo(NEW_ID)
  }

  // Ported from upstream's
  // packages/desktop-client/src/components/manager/CreateBudget.test.tsx (actualbudget/actual#9976)
  @Test
  fun `Keep the form when the budget couldn't be made`() = runVmTest { viewModel ->
    creator = BudgetCreator { _, _ -> null }
    viewModel.setForm(FORM)

    viewModel.state.test {
      assertThat(awaitItem()).isEqualTo(Idle)
      viewModel.create("Household")
      assertThat(awaitItem()).isEqualTo(Creating)
      assertThat(awaitItem()).isEqualTo(Failed)
    }

    viewModel.form.test { assertThat(awaitItem()).isEqualTo(FORM) }
    assertThat(preferences.lastOpenedBudgetId.get()).isNull()
  }

  @Test
  fun `Names on this device don't wait for the server's`() = runVmTest { viewModel ->
    files.writeMetadata(BudgetId("local"), server = null, DbMetadata(budgetName = "Holiday"))
    val file = UserFile(deleted = 0, fileId = BudgetId("cloud"), groupId = "group", name = "Home")
    coEvery { syncApi.fetchUserFiles(any()) } returns ListUserFilesResponse.Success(listOf(file))

    viewModel.existingNames.test {
      assertThat(awaitItem()).isNull()
      assertThat(awaitItem()).isEqualTo(setOf("Holiday"))
      assertThat(awaitItem()).isEqualTo(setOf("Holiday", "Home"))
    }
  }

  @Test
  fun `Names on this device are enough without the server`() = runVmTest { viewModel ->
    coEvery { syncApi.fetchUserFiles(any()) } throws IOException("offline")

    viewModel.existingNames.test {
      assertThat(awaitItem()).isNull()
      assertThat(awaitItem()).isEqualTo(emptySet())
      runCurrent()
      expectNoEvents()
    }
  }

  private fun TestScope.viewModel(): CreateBudgetViewModel {
    val contexts = TestCoroutineContexts(standardDispatcher)
    val uuids = UuidGenerator { "0123456789" }
    return CreateBudgetViewModel(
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
      opener =
        BudgetOpener(
          server = SERVER_URL,
          files = files,
          contexts = contexts,
          runLevels = runLevels,
          zipImporter = ZipBudgetImporter(mockk(), files, uuids, contexts),
          budgetCreator = { id, setup -> creator(id, setup) },
          uuids = uuids,
        ),
      viewModelContext = viewModelContext,
    )
  }

  private companion object {
    val TOKEN = Token("token")
    val SERVER_URL = ServerUrl(Https, "test.server.com")
    val NEW_ID = BudgetId("Household-0123456")
    val FORM =
      NewBudgetForm(
        budgetType = Tracking,
        numberFormat = DotComma,
        hideFraction = true,
        dateFormat = DdMmYyyyDot,
        firstDayOfWeek = Monday,
      )
    val SETUP =
      BudgetSetup(
        name = "Household",
        budgetType = Tracking,
        numberFormat = DotComma,
        hideFraction = true,
        dateFormat = DdMmYyyyDot,
        firstDayOfWeek = Monday,
      )
  }
}

package aktual.about.vm

import aktual.about.vm.ManageStorageState.Loaded
import aktual.apilog.ApiCallFilter
import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallRepository
import aktual.apilog.ApiCallSummary
import aktual.apilog.EndpointStats
import aktual.apilog.RecordedApiCall
import aktual.core.model.bytes
import aktual.core.utils.AppDirectory
import aktual.di.RunLevelController
import aktual.logging.LogStorage
import aktual.test.CoTemporaryFolder
import aktual.test.FakeRunLevelController
import aktual.test.FakeRunLevelState
import aktual.test.TestCoroutineContexts
import aktual.test.buildPreferences
import aktual.test.isEqualToList
import aktual.test.testBudgetFiles
import aktual.test.unconfinedDispatcher
import aktual.test.unconfinedViewModelContext
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path

class ManageStorageViewModelTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()
  private val apiCalls = FakeApiCallRepository()

  // The screen calls reload on resume
  private fun TestScope.buildViewModel(
    root: Path,
    logsDir: Path,
    runLevelController: RunLevelController = FakeRunLevelController(),
  ): ManageStorageViewModel =
    ManageStorageViewModel(
        files = testBudgetFiles(SYSTEM, root / "budgets"),
        appDirectory = AppDirectory { root },
        logStorage = LogStorage { logsDir },
        apiCalls = apiCalls,
        contexts = TestCoroutineContexts(unconfinedDispatcher),
        customThemeCache = UnusedCustomThemeCache,
        runLevelState = FakeRunLevelState(),
        runLevelController = runLevelController,
        dataStore = buildPreferences(),
        viewModelContext = unconfinedViewModelContext,
      )
      .apply { reload() }

  @Test
  fun `Logs inside app directory aren't double counted`() = runTest {
    val root = temporaryFolder.newFolder("app")
    write(root / "budgets" / "abc" / "db.sqlite", size = BUDGET_SIZE)
    write(root / "logs" / "2026-10-19.log", size = LOGS_SIZE)
    write(root / "other.txt", size = OTHER_SIZE)
    val viewModel = buildViewModel(root, logsDir = root / "logs")
    val rootSize = sizeOnDisk(root)

    viewModel.state.test {
      assertThat(awaitItem() as Loaded).all {
        prop(Loaded::totalSize).isEqualTo(rootSize.bytes)
        prop(Loaded::logsSize).isEqualTo(LOGS_SIZE.bytes)
        prop(Loaded::otherSize).isEqualTo((rootSize - BUDGET_SIZE - LOGS_SIZE).bytes)
      }
    }
  }

  @Test
  fun `Logs outside app directory are added to the total`() = runTest {
    val root = temporaryFolder.newFolder("app")
    val logsDir = temporaryFolder.newFolder("logs")
    write(root / "budgets" / "abc" / "db.sqlite", size = BUDGET_SIZE)
    write(logsDir / "2026-10-19.log", size = LOGS_SIZE)
    write(root / "other.txt", size = OTHER_SIZE)
    val viewModel = buildViewModel(root, logsDir)
    val rootSize = sizeOnDisk(root)

    viewModel.state.test {
      assertThat(awaitItem() as Loaded).all {
        prop(Loaded::totalSize).isEqualTo((rootSize + LOGS_SIZE).bytes)
        prop(Loaded::logsSize).isEqualTo(LOGS_SIZE.bytes)
        prop(Loaded::otherSize).isEqualTo((rootSize - BUDGET_SIZE).bytes)
      }
    }
  }

  @Test
  fun `Preferences are counted apart from other files`() = runTest {
    val root = temporaryFolder.newFolder("app")
    write(root / "settings.preferences_pb", size = PREFS_SIZE)
    write(root / "other.txt", size = OTHER_SIZE)
    val viewModel = buildViewModel(root, logsDir = root / "logs")
    val rootSize = sizeOnDisk(root)

    viewModel.state.test {
      assertThat(awaitItem() as Loaded).all {
        prop(Loaded::preferencesSize).isEqualTo(PREFS_SIZE.bytes)
        prop(Loaded::otherSize).isEqualTo((rootSize - PREFS_SIZE).bytes)
      }
    }
  }

  @Test
  fun `Clearing logs deletes only log files`() = runTest {
    val root = temporaryFolder.newFolder("app")
    val logsDir = root / "logs"
    write(logsDir / "log-2026-10-19.log", size = LOGS_SIZE)
    write(logsDir / "keep.txt", size = OTHER_SIZE)
    val viewModel = buildViewModel(root, logsDir)

    viewModel.state.test {
      assertThat((awaitItem() as Loaded).logsSize.numBytes).isGreaterThan(OTHER_SIZE)

      viewModel.clearLogs()

      assertThat(awaitItem() as Loaded).prop(Loaded::logsSize).isEqualTo(sizeOnDisk(logsDir).bytes)
      assertThat(FileSystem.SYSTEM.exists(logsDir / "keep.txt")).isTrue()
    }
  }

  @Test
  fun `API calls are counted apart from other files`() = runTest {
    val root = temporaryFolder.newFolder("app")
    write(root / "api-log.db", size = API_LOG_SIZE)
    write(root / "other.txt", size = OTHER_SIZE)
    apiCalls.size = API_LOG_SIZE
    val viewModel = buildViewModel(root, logsDir = root / "logs")
    val rootSize = sizeOnDisk(root)

    viewModel.state.test {
      assertThat(awaitItem() as Loaded).all {
        prop(Loaded::apiLogSize).isEqualTo(API_LOG_SIZE.bytes)
        prop(Loaded::otherSize).isEqualTo((rootSize - API_LOG_SIZE).bytes)
      }
    }
  }

  @Test
  fun `Clearing API calls goes through the repository and reloads`() = runTest {
    val root = temporaryFolder.newFolder("app")
    apiCalls.size = API_LOG_SIZE
    val viewModel = buildViewModel(root, logsDir = root / "logs")

    viewModel.state.test {
      assertThat((awaitItem() as Loaded).apiLogSize).isEqualTo(API_LOG_SIZE.bytes)

      viewModel.showSheet(ConfirmClearApiLog)
      assertThat((awaitItem() as Loaded).sheet).isEqualTo(ConfirmClearApiLog)

      viewModel.clearApiLog()
      assertThat(apiCalls.clears).isEqualTo(1)
      assertThat(expectMostRecentItem() as Loaded).all {
        prop(Loaded::apiLogSize).isEqualTo(0L.bytes)
        prop(Loaded::sheet).isEqualTo(None)
      }
    }
  }

  @Test
  fun `Clearing all files empties the API log and keeps its open files`() = runTest {
    val root = temporaryFolder.newFolder("app")
    write(root / "api-log.db", size = API_LOG_SIZE)
    write(root / "api-log.db-wal", size = API_LOG_SIZE)
    write(root / "other.txt", size = OTHER_SIZE)
    write(root / "budgets" / "abc" / "db.sqlite", size = BUDGET_SIZE)
    val runLevelController = FakeRunLevelController()
    val viewModel = buildViewModel(root, logsDir = root / "logs", runLevelController)

    viewModel.clearAllFiles()

    assertThat(runLevelController.serverClears).isEqualTo(1)
    assertThat(apiCalls.clears).isEqualTo(1)
    assertThat(FileSystem.SYSTEM.list(root).map { it.name }.sorted())
      .isEqualToList("api-log.db", "api-log.db-wal")
  }

  private class FakeApiCallRepository : ApiCallRepository {
    var size = 0L
    var clears = 0

    override fun observeCalls(filter: ApiCallFilter): Flow<List<ApiCallSummary>> =
      flowOf(emptyList())

    override suspend fun call(id: ApiCallId): RecordedApiCall? = null

    override suspend fun callsAfter(id: ApiCallId?, limit: Int): List<RecordedApiCall> = emptyList()

    override suspend fun endpointStats(since: Instant?): List<EndpointStats> = emptyList()

    override suspend fun storageSize(): Long = size

    override fun ownsFile(name: String): Boolean = name.startsWith("api-log.db")

    override suspend fun clear() {
      clears++
      size = 0L
    }
  }

  private fun write(path: Path, size: Long) {
    path.parent?.let(FileSystem.SYSTEM::createDirectories)
    FileSystem.SYSTEM.write(path) { write(ByteArray(size.toInt())) }
  }

  // Directory entries have a size too, so measure the tree the same way the VM does
  private fun sizeOnDisk(path: Path): Long =
    FileSystem.SYSTEM.listRecursively(path).sumOf { FileSystem.SYSTEM.metadata(it).size ?: 0L }

  private companion object {
    const val BUDGET_SIZE = 1000L
    const val LOGS_SIZE = 200L
    const val OTHER_SIZE = 30L
    const val PREFS_SIZE = 50L
    const val API_LOG_SIZE = 400L
  }
}

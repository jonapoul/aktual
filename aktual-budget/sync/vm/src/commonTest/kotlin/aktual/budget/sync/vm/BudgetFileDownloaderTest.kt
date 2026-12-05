package aktual.budget.sync.vm

import aktual.api.client.SyncApiImpl
import aktual.budget.model.BudgetId
import aktual.budget.sync.vm.DownloadState.Done
import aktual.budget.sync.vm.DownloadState.Failure
import aktual.budget.sync.vm.DownloadState.InProgress
import aktual.budget.utils.BudgetFiles
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.bytes
import aktual.test.TemporaryFolder
import aktual.test.emptyMockEngine
import aktual.test.enqueueResponse
import aktual.test.existsOn
import aktual.test.testBudgetFiles
import aktual.test.testHttpClient
import alakazam.test.TestCoroutineContexts
import alakazam.test.unconfinedDispatcher
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import java.net.NoRouteToHostException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path

class BudgetFileDownloaderTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private lateinit var budgetFileDownloader: BudgetFileDownloader
  private lateinit var budgetFiles: BudgetFiles
  private lateinit var mockEngine: MockEngine.Queue

  @BeforeTest
  fun before() {
    mockEngine = emptyMockEngine()
  }

  private fun runDownloaderTest(
    syncApi: SyncApiImpl =
      SyncApiImpl(
        serverUrl = SERVER_URL,
        client = testHttpClient(mockEngine),
        fileSystem = SYSTEM,
      ),
    action: suspend TestScope.() -> Unit,
  ) = runTest {
    budgetFiles = testBudgetFiles(temporaryFolder)
    budgetFileDownloader =
      BudgetFileDownloader(
        contexts = TestCoroutineContexts(unconfinedDispatcher),
        budgetFiles = budgetFiles,
        syncApi = syncApi,
        token = TOKEN,
        server = SERVER_URL,
      )
    action()
  }

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  @Test
  fun `Succeed downloading`() = runDownloaderTest {
    // given
    val dataSize = 1024.bytes
    val data = ByteArray(dataSize.numBytes.toInt()) { (it % Byte.MAX_VALUE).toByte() }
    mockEngine.enqueueResponse(data)

    // when
    budgetFileDownloader.download(BUDGET_ID).test {
      // Then progress state is emitted
      var state = awaitItem()
      while (state !is Done) {
        assertThat(state).isInstanceOf<InProgress>()
        state = awaitItem()
      }

      // and the final state is done
      val finalState = state
      assertThat(finalState).isInstanceOf<Done>()
      assertThat(finalState.total).isEqualTo(dataSize)

      // and it contains all our data, nothing more or less
      val path = budgetFiles.encryptedZip(BUDGET_ID)
      assertThat(path).existsOn(SYSTEM)
      val downloadedData = FileSystem.SYSTEM.read(path) { readByteArray() }
      assertThat(downloadedData).isEqualTo(data)

      awaitComplete()
    }
  }

  @Test
  fun `Handle network failure`() = runDownloaderTest {
    // given the API call throws network exception
    mockEngine += { throw NoRouteToHostException() }

    // when
    budgetFileDownloader.download(BUDGET_ID).test {
      // Then progress state is emitted
      var state = awaitItem()
      while (state is InProgress) {
        state = awaitItem()
      }

      // and the final state is a network failure
      assertThat(state).isInstanceOf<Failure.IO>()

      // and only the temp dir was created
      assertThat(temporaryFolder.list().map(Path::toFile))
        .isEqualTo(listOf(budgetFiles.tmp().toFile()))

      awaitComplete()
    }
  }

  @Test
  fun `Handle HTTP failure`() = runDownloaderTest {
    // given the API call returns error code
    mockEngine += { respondError(NotFound) }

    // when
    budgetFileDownloader.download(BUDGET_ID).test {
      // Then in progress momentarily
      var state = awaitItem()
      while (state is InProgress) {
        state = awaitItem()
      }

      // Then HTTP state is the result
      assertThat(state).isInstanceOf<Failure.Http>()
      awaitComplete()
    }

    // and only the temp dir was created
    assertThat(temporaryFolder.list().map(Path::toFile))
      .isEqualTo(listOf(budgetFiles.tmp().toFile()))
  }

  private companion object {
    val TOKEN = Token("abc-123")
    val BUDGET_ID = BudgetId("xyz-789")
    val SERVER_URL = ServerUrl(Https, "actual.website.com")
  }
}

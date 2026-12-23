package aktual.core.connection

import aktual.api.client.BaseApi
import aktual.api.model.base.Build
import aktual.api.model.base.InfoResponse
import aktual.core.model.AktualVersions
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.ForegroundStateHolder
import aktual.core.model.PingStateHolder
import aktual.core.utils.LoopController
import aktual.di.ServerChosenCoroutineScope
import aktual.test.FiniteLoopController
import aktual.test.SingleLoopController
import aktual.test.TestBuildConfig
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.unconfinedDispatcher
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okio.IOException

class ServerVersionFetcherTest {
  // real
  private lateinit var fetcher: ServerVersionFetcher
  private lateinit var versionsStateHolder: AktualVersionsStateHolder
  private lateinit var pingStateHolder: PingStateHolder
  private lateinit var foregroundState: ForegroundStateHolder

  // fake
  private var fetches = 0
  private var response: () -> InfoResponse = { error("Unused") }
  private val baseApi = BaseApi {
    fetches++
    response()
  }

  @BeforeTest
  fun before() {
    versionsStateHolder = AktualVersionsStateHolder(TestBuildConfig)
    pingStateHolder = PingStateHolder()
    foregroundState = ForegroundStateHolder()
  }

  @AfterTest
  fun after() {
    fetcher.close()
  }

  private fun TestScope.build(loopController: LoopController = SingleLoopController()) {
    fetcher =
      ServerVersionFetcher(
        contexts = TestCoroutineContexts(unconfinedDispatcher),
        baseApi = baseApi,
        versionsStateHolder = versionsStateHolder,
        pingStateHolder = pingStateHolder,
        foregroundState = foregroundState,
        loopController = loopController,
        scope = ServerChosenCoroutineScope(this),
      )
  }

  @Test
  fun `Nothing fetched when not pinging`() = runTest {
    // Given
    build()
    fetcher.initialize()
    advanceUntilIdle()

    // When / Then
    versionsStateHolder.test {
      assertThatNextEmissionIsEqualTo(emptyState())
      advanceUntilIdle()
      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
    fetcher.close()
  }

  @Test
  fun `Valid fetch response`() = runTest {
    // Given
    build()
    response = { VALID_RESPONSE }

    // When
    versionsStateHolder.test {
      assertThatNextEmissionIsEqualTo(emptyState())

      fetcher.initialize()
      pingStateHolder.update { Success }

      // Then
      assertThat(awaitItem().server).isEqualTo("1.2.3")
      cancelAndIgnoreRemainingEvents()
    }
    fetcher.close()
  }

  @Test
  fun `Fetched again when the app comes back to the foreground`() = runTest {
    // Given
    build(FiniteLoopController(maxLoops = 2))
    response = { VALID_RESPONSE }
    fetcher.initialize()
    pingStateHolder.update { Success }
    advanceUntilIdle()

    // When
    foregroundState.update { false }
    advanceUntilIdle()
    foregroundState.update { true }
    advanceUntilIdle()

    // Then
    assertThat(fetches).isEqualTo(2)
    assertThat(versionsStateHolder.value.server).isEqualTo("1.2.3")
    fetcher.close()
  }

  // Fails if you run the full test suite, passes otherwise
  @Test
  @Ignore
  fun `Failed then successful fetch response`() = runTest {
    // Given
    val failureReason = "SOMETHING BROKE"
    response = { if (fetches == 1) throw IOException(failureReason) else VALID_RESPONSE }

    val loopController = FiniteLoopController(maxLoops = 2)
    build(loopController)

    // When
    versionsStateHolder.test {
      assertThatNextEmissionIsEqualTo(emptyState())

      fetcher.initialize()
      pingStateHolder.update { Success }

      // Then
      assertThat(awaitItem().server).isEqualTo("1.2.3")
      cancelAndIgnoreRemainingEvents()
    }
    fetcher.close()
  }

  private fun emptyState() = AktualVersions(TestBuildConfig.versionName, server = null)

  private companion object {
    val VALID_RESPONSE =
      InfoResponse(build = Build(name = "ABC", description = "XYZ", version = "1.2.3"))
  }
}

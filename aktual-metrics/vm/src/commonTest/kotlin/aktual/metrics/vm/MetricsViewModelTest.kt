package aktual.metrics.vm

import aktual.api.client.MetricsApi
import aktual.api.model.metrics.GetMetricsResponse
import aktual.core.model.bytes
import aktual.metrics.vm.MetricsState.Failure
import aktual.metrics.vm.MetricsState.Success
import aktual.test.TestClock
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okio.IOException

class MetricsViewModelTest {
  private var requests = 0
  private var onRequest: suspend () -> GetMetricsResponse = { error("Unused") }
  private val metricsApi = MetricsApi {
    requests++
    onRequest()
  }
  private lateinit var viewModel: MetricsViewModel

  private fun TestScope.buildViewModel() {
    viewModel =
      MetricsViewModel(
        metricsApi = metricsApi,
        contexts = TestCoroutineContexts(EmptyCoroutineContext),
        clock = TestClock(EXAMPLE_INSTANT),
        viewModelContext = viewModelContext,
      )
  }

  @Test
  fun `Fetch data on load and refresh`() = runTest {
    // given
    onRequest = {
      delay(200.milliseconds)
      GetMetricsResponse(EXAMPLE_MEMORY, EXAMPLE_UPTIME)
    }

    // when
    buildViewModel()
    viewModel.state.test {
      // then
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Success(EXAMPLE_MEMORY, EXAMPLE_UPTIME, EXAMPLE_INSTANT))
      assertThat(requests).isEqualTo(1)
      ensureAllEventsConsumed()

      // when
      viewModel.refresh()

      // then
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Success(EXAMPLE_MEMORY, EXAMPLE_UPTIME, EXAMPLE_INSTANT))
      assertThat(requests).isEqualTo(2)
      ensureAllEventsConsumed()

      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Disconnected on IO error`() = runTest {
    // given
    onRequest = {
      delay(200.milliseconds)
      throw IOException("Connection error")
    }

    // when
    buildViewModel()
    viewModel.state.test {
      // then
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Disconnected)
      ensureAllEventsConsumed()
      cancelAndIgnoreRemainingEvents()
    }

    assertThat(requests).isEqualTo(1)
  }

  @Test
  fun `Handle serialization exception`() = runTest {
    // given
    onRequest = { throw SerializationException("Failed lol") }

    // when
    buildViewModel()
    viewModel.state.test {
      // then
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Failure(cause = "Failed lol"))
      assertThat(requests).isEqualTo(1)
      ensureAllEventsConsumed()

      // when
      onRequest = { throw IOException("Connection problem") }
      viewModel.refresh()

      // then
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Disconnected)
      assertThat(requests).isEqualTo(2)
      ensureAllEventsConsumed()

      cancelAndIgnoreRemainingEvents()
    }
  }

  private companion object {
    // Mon Dec 08 2025 16:37:13.825
    private val EXAMPLE_INSTANT = Instant.fromEpochMilliseconds(1765211833825L)
    private val EXAMPLE_UPTIME = 123.days + 4.hours + 5.seconds + 678.milliseconds
    private val EXAMPLE_MEMORY =
      GetMetricsResponse.Memory(
        rss = 112377856L.bytes,
        heapTotal = 32088064L.bytes,
        heapUsed = 29558608L.bytes,
        external = 3925760L.bytes,
        arrayBuffers = 387791L.bytes,
      )
  }
}

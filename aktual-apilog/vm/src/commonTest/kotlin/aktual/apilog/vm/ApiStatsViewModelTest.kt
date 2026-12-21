package aktual.apilog.vm

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallSummary
import aktual.apilog.EndpointStats
import aktual.core.model.bytes
import aktual.core.utils.TimeZoneProvider
import aktual.test.viewModelContext
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

class ApiStatsViewModelTest {
  private val repository = FakeApiCallRepository()
  private val now = Instant.parse("2026-12-20T12:00:00Z")

  @Test
  fun `Maps stats and sorts by call count first`() = runTest {
    repository.stats =
      listOf(
        stats("/a", count = 2, failures = 1, bytes = 100),
        stats("/b", count = 5, failures = 0, bytes = 50),
      )

    viewModel().state.test {
      val loaded = awaitLoaded()
      assertThat(loaded.endpoints)
        .extracting(EndpointStatsItem::endpoint)
        .containsExactly("/b", "/a")
      assertThat(loaded.sort).isEqualTo(Calls)
      assertThat(loaded.descending).isTrue()
      val a = loaded.endpoints[1]
      assertThat(a.successRate).isEqualTo(0.5f)
      assertThat(a.totalBytes).isEqualTo(100.bytes)
      assertThat(a.lastCalled).isEqualTo(LocalDateTime(2026, 12, 20, 11, 0))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Sorting by the same column again flips the direction`() = runTest {
    repository.stats =
      listOf(
        stats("/a", count = 2, failures = 1, bytes = 100),
        stats("/b", count = 5, failures = 0, bytes = 50),
        stats("/c", count = 1, failures = 0, bytes = 75),
      )
    val viewModel = viewModel()

    viewModel.state.test {
      awaitLoaded()

      viewModel.sortBy(Data)
      assertThat(awaitLoaded().endpoints)
        .extracting(EndpointStatsItem::endpoint)
        .containsExactly("/a", "/c", "/b")

      viewModel.sortBy(Data)
      val flipped = awaitLoaded()
      assertThat(flipped.descending).isFalse()
      assertThat(flipped.endpoints)
        .extracting(EndpointStatsItem::endpoint)
        .containsExactly("/b", "/c", "/a")

      // Ties on success rate fall back to endpoint order
      viewModel.sortBy(SuccessRate)
      assertThat(awaitLoaded().endpoints)
        .extracting(EndpointStatsItem::endpoint)
        .containsExactly("/b", "/c", "/a")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Range limits stats to recent calls`() = runTest {
    val viewModel = viewModel()

    viewModel.state.test {
      assertThat(awaitLoaded().range).isEqualTo(AllTime)

      viewModel.setRange(LastHour)
      assertThat(awaitLoaded().range).isEqualTo(LastHour)

      viewModel.setRange(LastDay)
      assertThat(awaitLoaded().range).isEqualTo(LastDay)
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(repository.statsSince).containsExactly(null, now - 1.hours, now - 1.days)
  }

  @Test
  fun `Recalculates when calls change`() = runTest {
    val viewModel = viewModel()

    viewModel.state.test {
      assertThat(awaitLoaded().endpoints.size).isEqualTo(0)
      repository.stats = listOf(stats("/a", count = 1, failures = 0, bytes = 1))
      repository.calls.update { listOf(summary()) }
      assertThat(awaitLoaded().endpoints.size).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun stats(endpoint: String, count: Int, failures: Int, bytes: Long) =
    EndpointStats(
      client = Actual,
      method = "GET",
      endpoint = endpoint,
      count = count,
      failures = failures,
      medianDuration = 100.milliseconds,
      p95Duration = 200.milliseconds,
      maxDuration = 300.milliseconds,
      lastCalledAt = now - 1.hours,
      totalBytes = bytes,
    )

  private fun summary() =
    ApiCallSummary(
      id = ApiCallId(1),
      client = Actual,
      method = "GET",
      url = "https://example.com/a",
      endpoint = "/a",
      startedAt = now,
      duration = 100.milliseconds,
      outcome = Success,
      statusCode = 200,
    )

  private fun TestScope.viewModel() =
    ApiStatsViewModel(
      repository = repository,
      clock =
        object : Clock {
          override fun now() = this@ApiStatsViewModelTest.now
        },
      timeZones = TimeZoneProvider { TimeZone.UTC },
      viewModelContext = viewModelContext,
    )

  private suspend fun ReceiveTurbine<ApiStatsState>.awaitLoaded(): ApiStatsState.Loaded {
    var item = awaitItem()
    while (item !is Loaded) item = awaitItem()
    return item
  }
}

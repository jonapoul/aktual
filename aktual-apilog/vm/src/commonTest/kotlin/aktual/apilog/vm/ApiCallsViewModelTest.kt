package aktual.apilog.vm

import aktual.apilog.ApiCallFilter
import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallRepository
import aktual.apilog.ApiCallSummary
import aktual.apilog.ApiClient
import aktual.apilog.EndpointStats
import aktual.apilog.RecordedApiCall
import aktual.core.utils.TimeZoneProvider
import aktual.prefs.AppPreferencesImpl
import aktual.test.buildPreferences
import aktual.test.isEqualToSet
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

class ApiCallsViewModelTest {
  private val repository = FakeApiCallRepository()

  @Test
  fun `Shows calls with times in the local time zone`() = runTest {
    repository.calls.update { listOf(summary(id = 1, endpoint = "/info")) }
    val viewModel = viewModel()

    viewModel.state.test {
      val loaded = awaitLoaded()
      assertThat(loaded.totalCount).isEqualTo(1)
      assertThat(loaded.isRecording).isFalse()
      assertThat(loaded.calls.single())
        .isEqualTo(
          ApiCallItem(
            id = ApiCallId(1),
            client = Actual,
            method = "GET",
            endpoint = "/info",
            time = LocalDateTime(2026, 12, 20, 12, 0),
            duration = 120.milliseconds,
            outcome = Success,
            statusCode = 200,
          ),
        )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Filters keep the total count`() = runTest {
    repository.calls.update {
      listOf(
        summary(id = 2, endpoint = "/b", client = GitHub),
        summary(id = 1, endpoint = "/a"),
      )
    }
    val viewModel = viewModel()

    viewModel.state.test {
      assertThat(awaitLoaded().calls).extracting(ApiCallItem::endpoint).containsExactly("/b", "/a")

      viewModel.toggle(ApiClient.GitHub)
      val filtered = awaitLoaded()
      assertThat(filtered.calls).extracting(ApiCallItem::endpoint).containsExactly("/b")
      assertThat(filtered.totalCount).isEqualTo(2)
      assertThat(filtered.filters.clients).isEqualToSet(GitHub)

      viewModel.toggle(ApiClient.GitHub)
      assertThat(awaitLoaded().calls).hasSize(2)

      viewModel.search("/A")
      assertThat(awaitLoaded().calls).extracting(ApiCallItem::endpoint).containsExactly("/a")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Shows whether recording is on`() = runTest {
    val preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val viewModel = viewModel(preferences)

    viewModel.state.test {
      assertThat(awaitLoaded().isRecording).isFalse()
      preferences.recordApiCalls.set(true)
      assertThat(awaitLoaded().isRecording).isTrue()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Delete all clears the repository`() = runTest {
    repository.calls.update { listOf(summary(id = 1, endpoint = "/info")) }
    val viewModel = viewModel()

    viewModel.state.test {
      assertThat(awaitLoaded().totalCount).isEqualTo(1)
      viewModel.deleteAll()
      assertThat(awaitLoaded().totalCount).isEqualTo(0)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun TestScope.viewModel(
    preferences: AppPreferencesImpl = AppPreferencesImpl(buildPreferences(unconfinedDispatcher)),
  ) =
    ApiCallsViewModel(
      repository = repository,
      preferences = preferences,
      timeZones = TimeZoneProvider { TimeZone.UTC },
      viewModelContext = viewModelContext,
    )

  private suspend fun ReceiveTurbine<ApiCallsState>.awaitLoaded(): ApiCallsState.Loaded {
    var item = awaitItem()
    while (item !is Loaded) item = awaitItem()
    return item
  }

  private fun summary(id: Long, endpoint: String, client: ApiClient = Actual) =
    ApiCallSummary(
      id = ApiCallId(id),
      client = client,
      method = "GET",
      url = "https://example.com$endpoint",
      endpoint = endpoint,
      startedAt = Instant.parse("2026-12-20T12:00:00Z"),
      duration = 120.milliseconds,
      outcome = Success,
      statusCode = 200,
    )

  private class FakeApiCallRepository : ApiCallRepository {
    val calls = MutableStateFlow(emptyList<ApiCallSummary>())

    override fun observeCalls(filter: ApiCallFilter): Flow<List<ApiCallSummary>> =
      calls.map { list ->
        list.filter { call ->
          (filter.clients.isEmpty() || call.client in filter.clients) &&
            (filter.outcomes.isEmpty() || call.outcome in filter.outcomes) &&
            call.endpoint.contains(filter.query, ignoreCase = true)
        }
      }

    override suspend fun call(id: ApiCallId): RecordedApiCall? = null

    override suspend fun endpointStats(since: Instant?): List<EndpointStats> = emptyList()

    override suspend fun clear() {
      calls.update { emptyList() }
    }
  }
}

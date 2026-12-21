package aktual.apilog.vm

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallSummary
import aktual.apilog.ApiClient
import aktual.apilog.RecordedApiCall
import aktual.core.utils.AppDirectory
import aktual.core.utils.TimeZoneProvider
import aktual.prefs.AppPreferencesImpl
import aktual.test.CoTemporaryFolder
import aktual.test.TestBuildConfig
import aktual.test.TestCoroutineContexts
import aktual.test.buildPreferences
import aktual.test.isEqualToSet
import aktual.test.standardDispatcher
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import app.cash.burst.InterceptTest
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okio.FileSystem.Companion.SYSTEM

class ApiCallsViewModelTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()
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
      val searched = awaitLoaded()
      assertThat(searched.calls).extracting(ApiCallItem::endpoint).containsExactly("/a")
      assertThat(searched.filters.query).isEqualTo("/A")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Search query starts from the initial filters`() = runTest {
    val viewModel = viewModel(initialFilters = ApiCallFilters(query = "/info"))

    viewModel.query.test {
      assertThat(awaitItem()).isEqualTo("/info")
      viewModel.search("/sync")
      assertThat(awaitItem()).isEqualTo("/sync")
    }
  }

  @Test
  fun `Starts with the given filters`() = runTest {
    repository.calls.update {
      listOf(
        summary(id = 3, endpoint = "/sync/sync", client = GitHub),
        summary(id = 2, endpoint = "/sync/sync"),
        summary(id = 1, endpoint = "/info"),
      )
    }
    val filters = ApiCallFilters(clients = persistentSetOf(Actual), query = "/sync/sync")

    viewModel(initialFilters = filters).state.test {
      val loaded = awaitLoaded()
      assertThat(loaded.calls).extracting(ApiCallItem::id).containsExactly(ApiCallId(2))
      assertThat(loaded.filters).isEqualTo(filters)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Exports every call whatever the filters`() = runTest {
    repository.recorded[ApiCallId(1)] = RecordedApiCall(ApiCallId(1), apiCall())
    repository.recorded[ApiCallId(2)] = RecordedApiCall(ApiCallId(2), apiCall(method = "GET"))
    val viewModel = viewModel(initialFilters = ApiCallFilters(query = "nothing matches"))

    val export = assertNotNull(viewModel.exportHar())
    val output = ByteArrayOutputStream()
    export.write(output)
    val har = Json.parseToJsonElement(output.toString(Charsets.UTF_8)).jsonObject
    assertThat(har["log"]!!.jsonObject["entries"]!!.jsonArray).hasSize(2)

    assertThat(export.fileName).isEqualTo("aktual-api-calls.har")
    assertThat(SYSTEM.list(temporaryFolder.root)).hasSize(1)
    export.onDone()
    assertThat(SYSTEM.list(temporaryFolder.root)).isEmpty()
  }

  @Test
  fun `Each export writes its own file`() = runTest {
    repository.recorded[ApiCallId(1)] = RecordedApiCall(ApiCallId(1), apiCall())
    val viewModel = viewModel()

    val first = assertNotNull(viewModel.exportHar())
    val second = assertNotNull(viewModel.exportHar())
    assertThat(SYSTEM.list(temporaryFolder.root)).hasSize(2)
    second.onDone()
    first.write(ByteArrayOutputStream())
  }

  @Test
  fun `A failed export leaves no file behind`() = runTest {
    repository.recorded[ApiCallId(1)] = RecordedApiCall(ApiCallId(1), apiCall())
    repository.failPages = true
    val viewModel = viewModel()

    assertThat(viewModel.exportHar()).isNull()
    assertThat(SYSTEM.list(temporaryFolder.root)).isEmpty()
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
    initialFilters: ApiCallFilters = ApiCallFilters(),
  ) =
    ApiCallsViewModel(
      initialFilters = initialFilters,
      repository = repository,
      preferences = preferences,
      timeZones = TimeZoneProvider { TimeZone.UTC },
      contexts = TestCoroutineContexts(standardDispatcher),
      buildConfig = TestBuildConfig,
      directory = AppDirectory { temporaryFolder.root },
      fileSystem = SYSTEM,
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
}

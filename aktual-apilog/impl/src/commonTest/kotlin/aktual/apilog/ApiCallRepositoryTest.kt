package aktual.apilog

import aktual.apilog.db.ApiLogDatabase
import aktual.apilog.db.buildApiLogDatabase
import aktual.core.utils.AppDirectory
import aktual.di.AppCoroutineScope
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.CoTemporaryFolder
import aktual.test.TestClock
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.isEqualToList
import aktual.test.unconfinedDispatcher
import app.cash.burst.InterceptTest
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isLessThan
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import okio.FileSystem.Companion.SYSTEM

class ApiCallRepositoryTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()
  private lateinit var driver: SqlDriver
  private var now = NOW
  private lateinit var preferences: AppPreferences

  @BeforeTest
  fun before() {
    driver =
      JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, schema = ApiLogDatabase.Schema.synchronous())
  }

  @AfterTest
  fun after() {
    driver.close()
  }

  @Test
  fun `Recorded call reads back in full`() = runTest {
    val repository = repository()
    val call =
      apiCall(
        request =
          ApiMessage(
            headers = listOf(ApiHeader("Accept", "application/json"), ApiHeader("X-Empty", "")),
            contentType = "application/json",
            body = ApiBody("""{"a":1}""".encodeUtf8(), size = 7, truncated = false),
          ),
        response =
          ApiMessage(
            headers = listOf(ApiHeader("Content-Type", "application/octet-stream")),
            contentType = "application/octet-stream",
            body = ApiBody(bytes = null, size = 1_000_000, truncated = false),
          ),
      )

    repository.record(call)
    runCurrent()

    assertThat(repository.call(ApiCallId(1))).isEqualTo(RecordedApiCall(ApiCallId(1), call))
  }

  @Test
  fun `Calls read back a page at a time, oldest first`() = runTest {
    val repository = repository()
    repository.record(apiCall(endpoint = "GET /a"))
    repository.record(apiCall(endpoint = "GET /b"))
    repository.record(apiCall(endpoint = "GET /c"))
    runCurrent()

    val first = repository.callsAfter(id = null, limit = 2)
    assertThat(first.map { it.call.endpoint }).isEqualToList("GET /a", "GET /b")
    val second = repository.callsAfter(id = first.last().id, limit = 2)
    assertThat(second.map { it.call.endpoint }).isEqualToList("GET /c")
  }

  @Test
  fun `Failed call without response reads back`() = runTest {
    val repository = repository()
    val call =
      apiCall(
        outcome = Failure,
        statusCode = null,
        error = ApiCallError("java.io.IOException", "Connection reset"),
        response = null,
      )

    repository.record(call)
    runCurrent()

    assertThat(repository.call(ApiCallId(1))?.call).isEqualTo(call)
  }

  @Test
  fun `Missing call is null`() = runTest {
    assertThat(repository().call(ApiCallId(123))).isNull()
  }

  @Test
  fun `Summaries are newest first and filtered`() = runTest {
    val repository = repository()
    repository.record(apiCall(endpoint = "GET /a"))
    repository.record(apiCall(client = GitHub, endpoint = "GET /b"))
    repository.record(apiCall(endpoint = "POST /c", outcome = HttpError))
    runCurrent()

    repository.observeCalls().test {
      assertThat(awaitItem().map { it.endpoint }).isEqualToList("POST /c", "GET /b", "GET /a")
    }

    repository.observeCalls(ApiCallFilter(clients = setOf(Actual))).test {
      assertThat(awaitItem().map { it.endpoint }).isEqualToList("POST /c", "GET /a")
    }

    repository.observeCalls(ApiCallFilter(outcomes = setOf(HttpError))).test {
      assertThat(awaitItem().map { it.endpoint }).isEqualToList("POST /c")
    }

    repository.observeCalls(ApiCallFilter(query = "/B")).test {
      assertThat(awaitItem().map { it.endpoint }).isEqualToList("GET /b")
    }
  }

  @Test
  fun `Observed calls update on insert and clear`() = runTest {
    val repository = repository()

    repository.observeCalls().test {
      assertThat(awaitItem()).isEmpty()

      repository.record(apiCall())
      runCurrent()
      assertThat(awaitItem().map { it.id }).isEqualToList(ApiCallId(1))

      repository.clear()
      assertThatNextEmissionIsEqualTo(emptyList())
    }
  }

  @Test
  fun `Calls past the max age are pruned`() = runTest {
    val repository = repository()
    repository.record(apiCall(endpoint = "old", startedAt = NOW - 8.days))
    repository.record(apiCall(endpoint = "new", startedAt = NOW - 6.days))
    runCurrent()

    repository.observeCalls().test {
      assertThat(awaitItem().map { it.endpoint }).isEqualToList("new")
    }
  }

  @Test
  fun `Old calls are pruned at startup`() = runTest {
    repository().record(apiCall(startedAt = NOW - 1.days))
    runCurrent()

    now = NOW + 7.days
    val repository = repository()
    runCurrent()

    repository.observeCalls().test { assertThat(awaitItem()).isEmpty() }
  }

  @Test
  fun `Only the newest calls are kept`() = runTest {
    val repository = repository()
    // Let each one write, since the pending queue holds fewer than MAX_CALLS
    repeat(ApiLogLimits.MAX_CALLS.toInt() + 5) {
      repository.record(apiCall())
      runCurrent()
    }

    repository.observeCalls().test {
      val ids = awaitItem().map { it.id.value }
      assertThat(ids.size).isEqualTo(ApiLogLimits.MAX_CALLS.toInt())
      assertThat(ids.last()).isEqualTo(6L)
    }
  }

  @Test
  fun `Endpoint stats`() = runTest {
    val repository = repository()
    listOf(100, 300, 200, 400, 1000).forEachIndexed { i, ms ->
      repository.record(
        apiCall(
          endpoint = "GET /a",
          duration = ms.milliseconds,
          startedAt = NOW - (10 - i).milliseconds,
          outcome = if (i == 0) HttpError else Success,
          request = ApiMessage(emptyList(), null, ApiBody(null, size = 10, truncated = false)),
        ),
      )
    }
    repository.record(apiCall(endpoint = "GET /b", startedAt = NOW - 2.days))
    runCurrent()

    val stats = repository.endpointStats()
    assertThat(stats).extracting(EndpointStats::endpoint).isEqualToList("GET /a", "GET /b")
    assertThat(stats.first()).all {
      prop(EndpointStats::count).isEqualTo(5)
      prop(EndpointStats::failures).isEqualTo(1)
      prop(EndpointStats::medianDuration).isEqualTo(300.milliseconds)
      prop(EndpointStats::p95Duration).isEqualTo(1000.milliseconds)
      prop(EndpointStats::maxDuration).isEqualTo(1000.milliseconds)
      prop(EndpointStats::lastCalledAt).isEqualTo(NOW - 6.milliseconds)
      prop(EndpointStats::totalBytes).isEqualTo(50L)
    }

    assertThat(repository.endpointStats(since = NOW - 1.days).map { it.endpoint })
      .isEqualToList("GET /a")
  }

  @Test
  fun `Storage size sums the database and its WAL files`() = runTest {
    val repository = repository()
    assertThat(repository.storageSize()).isEqualTo(0L)

    write("api-log.db", size = 100)
    write("api-log.db-wal", size = 20)
    write("api-log.db-shm", size = 3)
    write("other.db", size = 1000)
    assertThat(repository.storageSize()).isEqualTo(123L)
  }

  @Test
  fun `Clear shrinks the database file`() = runTest {
    driver.close()
    val file = temporaryFolder.root / "api-log.db"
    driver = JdbcSqliteDriver("jdbc:sqlite:$file", schema = ApiLogDatabase.Schema.synchronous())
    val repository = repository()
    val body =
      ApiBody(ByteArray(BIG_BODY).toByteString(), size = BIG_BODY.toLong(), truncated = false)
    repeat(BIG_CALLS) {
      repository.record(apiCall(request = ApiMessage(emptyList(), "text/plain", body)))
    }
    runCurrent()
    val before = repository.storageSize()

    repository.clear()
    assertThat(repository.storageSize()).isLessThan(before / 2)
  }

  @Test
  fun `Clear deletes every call and vacuums`() = runTest {
    val repository = repository()
    repository.record(apiCall())
    runCurrent()
    assertThat(repository.endpointStats().size).isEqualTo(1)

    repository.clear()
    assertThat(repository.endpointStats().size).isEqualTo(0)
  }

  @Test
  fun `Owns only the database files`() = runTest {
    val repository = repository()
    assertThat(repository.ownsFile("api-log.db")).isTrue()
    assertThat(repository.ownsFile("api-log.db-wal")).isTrue()
    assertThat(repository.ownsFile("api-log.db-shm")).isTrue()
    assertThat(repository.ownsFile("api-log.db.bak")).isFalse()
    assertThat(repository.ownsFile("budgets")).isFalse()
  }

  private fun write(name: String, size: Int) =
    SYSTEM.write(temporaryFolder.root / name) { write(ByteArray(size)) }

  @Test
  fun `Enabled follows the preference`() = runTest {
    val repository = repository()
    assertThat(repository.isEnabled()).isFalse()

    preferences.recordApiCalls.set(true)
    assertThat(repository.isEnabled()).isTrue()
  }

  private fun TestScope.repository(): ApiCallRepositoryImpl {
    if (!::preferences.isInitialized) {
      preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    }
    return ApiCallRepositoryImpl(
      database = buildApiLogDatabase(driver),
      scope = AppCoroutineScope(backgroundScope),
      contexts = TestCoroutineContexts(EmptyCoroutineContext),
      clock = TestClock { now },
      preferences = preferences,
      directory = AppDirectory { temporaryFolder.root },
      fileSystem = SYSTEM,
    )
  }

  private fun apiCall(
    client: ApiClient = Actual,
    endpoint: String = "GET /info",
    startedAt: Instant = NOW,
    duration: Duration = 123.milliseconds,
    outcome: ApiCallOutcome = Success,
    statusCode: Int? = 200,
    error: ApiCallError? = null,
    request: ApiMessage = ApiMessage(emptyList(), contentType = null, body = null),
    response: ApiMessage? = ApiMessage(emptyList(), contentType = null, body = null),
  ) =
    ApiCall(
      client = client,
      method = endpoint.substringBefore(" "),
      url = "https://example.com/${endpoint.substringAfter(" ")}",
      endpoint = endpoint,
      startedAt = startedAt,
      duration = duration,
      outcome = outcome,
      statusCode = statusCode,
      error = error,
      request = request,
      response = response,
    )

  private companion object {
    val NOW: Instant = Instant.parse("2026-12-20T12:00:00Z")
    const val BIG_BODY = 64 * 1024
    const val BIG_CALLS = 30
  }
}

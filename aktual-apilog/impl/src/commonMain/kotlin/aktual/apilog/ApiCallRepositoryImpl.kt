package aktual.apilog

import aktual.apilog.ApiLogLimits.MAX_CALLS
import aktual.apilog.ApiLogLimits.MaxAge
import aktual.apilog.db.ApiLogDatabase
import aktual.apilog.db.ApiLogDatabaseContainer.FILE_NAME
import aktual.apilog.db.Api_calls
import aktual.apilog.db.StatsRows
import aktual.apilog.db.Summaries
import aktual.core.utils.AppDirectory
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.runSuspendCatching
import aktual.di.AppCoroutineScope
import aktual.di.AppScope
import aktual.log
import aktual.prefs.AppPreferences
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlin.math.ceil
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.ByteString
import okio.FileSystem

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding<ApiCallRecorder>())
@ContributesBinding(AppScope::class, binding<ApiCallRepository>())
class ApiCallRepositoryImpl
internal constructor(
  database: ApiLogDatabase,
  scope: AppCoroutineScope,
  private val contexts: CoroutineContexts,
  private val clock: Clock,
  private val preferences: AppPreferences,
  private val directory: AppDirectory,
  private val fileSystem: FileSystem,
) : ApiCallRecorder, ApiCallRepository {
  private val queries = database.apiCallsQueries

  // Drops the oldest pending call rather than blocking a request when writes fall behind
  private val pending = Channel<ApiCall>(PENDING_CAPACITY, DROP_OLDEST)

  init {
    scope.launch(contexts.io) { writePending() }
  }

  override suspend fun isEnabled(): Boolean = preferences.recordApiCalls.get()

  override suspend fun recordsSyncData(): Boolean = preferences.recordSyncData.get()

  override fun record(call: ApiCall) {
    pending.trySend(call)
  }

  override fun observeCalls(filter: ApiCallFilter): Flow<List<ApiCallSummary>> =
    queries
      .summaries()
      .asFlow()
      .map { query -> query.awaitAsList().map { it.toSummary() }.filter { filter.matches(it) } }
      .distinctUntilChanged()
      .flowOn(contexts.io)

  override suspend fun call(id: ApiCallId): RecordedApiCall? =
    withContext(contexts.io) { queries.getById(id).awaitAsOneOrNull()?.toRecorded() }

  override suspend fun callsAfter(id: ApiCallId?, limit: Int): List<RecordedApiCall> =
    withContext(contexts.io) {
      queries.callsAfter(after = id ?: ApiCallId(0), limit = limit.toLong()).awaitAsList().map {
        it.toRecorded()
      }
    }

  override suspend fun endpointStats(since: Instant?): List<EndpointStats> =
    withContext(contexts.io) {
      queries
        .statsRows(since ?: DISTANT_PAST)
        .awaitAsList()
        .groupBy { Triple(it.client, it.method, it.endpoint) }
        .map { (key, rows) -> stats(key, rows) }
        .sortedByDescending { it.count }
    }

  override suspend fun storageSize(): Long =
    withContext(contexts.io) {
      DatabaseFileSuffixes.sumOf { suffix ->
        fileSystem.metadataOrNull(directory / "$FILE_NAME$suffix")?.size ?: 0L
      }
    }

  override fun ownsFile(name: String): Boolean = DatabaseFileSuffixes.any {
    name == "$FILE_NAME$it"
  }

  override suspend fun clear() {
    withContext(contexts.io) {
      queries.deleteAll()
      // The calls are already gone, so a busy database only leaves the file its old size
      runSuspendCatching(::shrink).onFailure { log.w(TAG, it) { "Failed shrinking the API log" } }
    }
  }

  private suspend fun shrink() {
    queries.vacuum()
    queries.checkpoint()
  }

  private suspend fun writePending() {
    prune()
    for (first in pending) {
      val batch = buildList {
        add(first)
        while (size < MAX_BATCH) add(pending.tryReceive().getOrNull() ?: break)
      }
      runSuspendCatching { insert(batch) }
        .onFailure { log.w(TAG, it) { "Failed recording ${batch.size} API calls" } }
    }
  }

  private suspend fun insert(calls: List<ApiCall>) {
    queries.transaction {
      calls.forEach { insert(it) }
      pruneInTransaction()
    }
  }

  private suspend fun prune() {
    runSuspendCatching { queries.transaction { pruneInTransaction() } }
      .onFailure { log.w(TAG, it) { "Failed pruning API calls" } }
  }

  private suspend fun pruneInTransaction() {
    queries.deleteOlderThan(clock.now() - MaxAge)
    queries.deleteAllButNewest(MAX_CALLS)
  }

  private suspend fun insert(call: ApiCall) {
    with(call) {
      queries.insert(
        client = client,
        method = method,
        url = url,
        endpoint = endpoint,
        started_at = startedAt,
        duration = duration,
        outcome = outcome,
        status_code = statusCode,
        error_type = error?.type,
        error_message = error?.message,
        request_headers = request.headers.encode(),
        request_content_type = request.contentType,
        request_body = request.body?.bytes,
        request_size = request.body?.size,
        request_truncated = request.body?.truncated ?: false,
        response_headers = response?.headers?.encode(),
        response_content_type = response?.contentType,
        response_body = response?.body?.bytes,
        response_size = response?.body?.size,
        response_truncated = response?.body?.truncated ?: false,
      )
    }
  }

  private fun stats(key: Triple<ApiClient, String, String>, rows: List<StatsRows>): EndpointStats {
    val durations = rows.map { it.duration }.sorted()
    return EndpointStats(
      client = key.first,
      method = key.second,
      endpoint = key.third,
      count = rows.size,
      failures = rows.count { it.outcome != Success },
      medianDuration = durations.percentile(MEDIAN),
      p95Duration = durations.percentile(P95),
      maxDuration = durations.last(),
      lastCalledAt = rows.maxOf { it.started_at },
      totalBytes = rows.sumOf { (it.request_size ?: 0L) + (it.response_size ?: 0L) },
    )
  }

  // Nearest-rank percentile of an already sorted, non-empty list
  private fun List<Duration>.percentile(fraction: Double): Duration =
    get((ceil(fraction * size).toInt() - 1).coerceIn(indices))

  private fun ApiCallFilter.matches(summary: ApiCallSummary): Boolean =
    (clients.isEmpty() || summary.client in clients) &&
      (outcomes.isEmpty() || summary.outcome in outcomes) &&
      (query.isBlank() ||
        summary.endpoint.contains(query, ignoreCase = true) ||
        summary.url.contains(query, ignoreCase = true))

  private fun Summaries.toSummary() =
    ApiCallSummary(
      id = id,
      client = client,
      method = method,
      url = url,
      endpoint = endpoint,
      startedAt = started_at,
      duration = duration,
      outcome = outcome,
      statusCode = status_code,
    )

  private fun Api_calls.toRecorded() =
    RecordedApiCall(
      id = id,
      call =
        ApiCall(
          client = client,
          method = method,
          url = url,
          endpoint = endpoint,
          startedAt = started_at,
          duration = duration,
          outcome = outcome,
          statusCode = status_code,
          error = error_type?.let { ApiCallError(it, error_message) },
          request =
            ApiMessage(
              headers = request_headers.decodeHeaders(),
              contentType = request_content_type,
              body = body(request_body, request_size, request_truncated),
            ),
          response =
            response_headers?.let { headers ->
              ApiMessage(
                headers = headers.decodeHeaders(),
                contentType = response_content_type,
                body = body(response_body, response_size, response_truncated),
              )
            },
        ),
    )

  private fun body(bytes: ByteString?, size: Long?, truncated: Boolean): ApiBody? =
    if (bytes == null && size == null) null else ApiBody(bytes, size, truncated)

  // One "name: value" line per header. Header values can't contain line breaks
  private fun List<ApiHeader>.encode(): String = joinToString("\n") { "${it.name}: ${it.value}" }

  private fun String.decodeHeaders(): List<ApiHeader> =
    lineSequence()
      .filter { it.isNotEmpty() }
      .map { line -> ApiHeader(line.substringBefore(": "), line.substringAfter(": ", "")) }
      .toList()

  private companion object {
    const val TAG = "ApiCallRepository"
    const val PENDING_CAPACITY = 256
    const val MAX_BATCH = 50
    const val MEDIAN = 0.5
    const val P95 = 0.95

    // SQLite keeps WAL mode's log and shared memory beside the database
    val DatabaseFileSuffixes = listOf("", "-wal", "-shm")
  }
}

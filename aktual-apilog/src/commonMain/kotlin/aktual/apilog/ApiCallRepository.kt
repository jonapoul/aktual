package aktual.apilog

import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

interface ApiCallRecorder {
  suspend fun isEnabled(): Boolean

  // Whether to keep /sync/sync bodies, which hold budget data, rather than just their size
  suspend fun recordsSyncData(): Boolean = false

  // Never blocks or throws, so it's safe to call from the request path
  fun record(call: ApiCall)

  companion object {
    val Disabled: ApiCallRecorder =
      object : ApiCallRecorder {
        override suspend fun isEnabled() = false

        override fun record(call: ApiCall) = Unit
      }
  }
}

interface ApiCallRepository {
  fun observeCalls(filter: ApiCallFilter = ApiCallFilter()): Flow<List<ApiCallSummary>>

  suspend fun call(id: ApiCallId): RecordedApiCall?

  // Up to [limit] calls in full after [id], or from the oldest when null, oldest first
  suspend fun callsAfter(id: ApiCallId?, limit: Int): List<RecordedApiCall>

  suspend fun endpointStats(since: Instant? = null): List<EndpointStats>

  // Bytes on disk, the database file plus its WAL and shared memory files
  suspend fun storageSize(): Long

  // Whether a file in the app directory is one of those, which mustn't be deleted while it's open
  fun ownsFile(name: String): Boolean

  // Deletes every call and shrinks the file, so storageSize drops straight away
  suspend fun clear()
}

object ApiLogLimits {
  const val MAX_CALLS = 2000L
  const val MAX_BODY_BYTES = 64L * 1024
  val MaxAge = 7.days
}

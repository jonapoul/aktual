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

  suspend fun endpointStats(since: Instant? = null): List<EndpointStats>

  suspend fun clear()
}

object ApiLogLimits {
  const val MAX_CALLS = 2000L
  const val MAX_BODY_BYTES = 64L * 1024
  val MaxAge = 7.days
}

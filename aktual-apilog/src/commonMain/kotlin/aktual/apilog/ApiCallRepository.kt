package aktual.apilog

import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

fun interface ApiCallRecorder {
  // Never blocks or throws, so it's safe to call from the request path
  fun record(call: ApiCall)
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

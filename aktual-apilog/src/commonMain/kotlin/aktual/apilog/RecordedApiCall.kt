package aktual.apilog

import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Instant

@JvmInline value class ApiCallId(val value: Long)

data class RecordedApiCall(val id: ApiCallId, val call: ApiCall)

// The fields shown in a list, without headers or bodies
data class ApiCallSummary(
  val id: ApiCallId,
  val client: ApiClient,
  val method: String,
  val url: String,
  val endpoint: String,
  val startedAt: Instant,
  val duration: Duration,
  val outcome: ApiCallOutcome,
  val statusCode: Int?,
)

data class ApiCallFilter(
  val clients: Set<ApiClient> = emptySet(),
  val outcomes: Set<ApiCallOutcome> = emptySet(),
  val query: String = "",
)

data class EndpointStats(
  val client: ApiClient,
  val method: String,
  val endpoint: String,
  val count: Int,
  val failures: Int,
  val medianDuration: Duration,
  val p95Duration: Duration,
  val maxDuration: Duration,
  val lastCalledAt: Instant,
  val totalBytes: Long,
)

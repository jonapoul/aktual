package aktual.apilog

import kotlin.time.Duration
import kotlin.time.Instant
import okio.ByteString

data class ApiCall(
  val client: ApiClient,
  val method: String,
  val url: String,
  val endpoint: String,
  val startedAt: Instant,
  val duration: Duration,
  val outcome: ApiCallOutcome,
  val statusCode: Int?,
  val error: ApiCallError?,
  val request: ApiMessage,
  val response: ApiMessage?,
)

enum class ApiClient {
  Actual,
  Theme,
  GitHub,
  OpenStreetMap,
}

enum class ApiCallOutcome {
  Success,
  HttpError,
  Failure,
}

data class ApiCallError(val type: String, val message: String?)

data class ApiMessage(
  val headers: List<ApiHeader>,
  val contentType: String?,
  val body: ApiBody?,
)

data class ApiHeader(val name: String, val value: String)

/**
 * [bytes] is null when the body wasn't stored, e.g. streamed file uploads. [size] is the full size
 * when known, even if [bytes] holds less of it.
 */
data class ApiBody(val bytes: ByteString?, val size: Long?, val truncated: Boolean)

/**
 * Whether [path] is the Actual server's `/sync/sync` endpoint, whose protobuf bodies are stored and
 * decoded for display. Matches the end so servers hosted under a sub-path count too.
 */
fun isSyncPath(path: String): Boolean = path.trimEnd('/').endsWith("/sync/sync")

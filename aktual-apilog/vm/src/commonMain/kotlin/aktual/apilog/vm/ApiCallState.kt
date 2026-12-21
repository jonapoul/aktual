package aktual.apilog.vm

import aktual.apilog.ApiCallError
import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import aktual.apilog.ApiHeader
import aktual.core.model.Bytes
import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDateTime

@Immutable
sealed interface ApiCallState {
  data object Loading : ApiCallState

  data object Missing : ApiCallState

  // canReveal when the call holds hidden sync values, which revealed then shows
  data class Loaded(
    val call: ApiCallDetails,
    val canReveal: Boolean = false,
    val revealed: Boolean = false,
  ) : ApiCallState
}

@Immutable
data class ApiCallDetails(
  val id: ApiCallId,
  val client: ApiClient,
  val method: String,
  val url: String,
  val endpoint: String,
  val time: LocalDateTime,
  val duration: Duration,
  val outcome: ApiCallOutcome,
  val statusCode: Int?,
  val error: ApiCallError?,
  val request: ApiMessageDetails,
  val response: ApiMessageDetails?,
  // The whole call as plain text, for sharing
  val text: String,
  val curl: String,
)

@Immutable
data class ApiMessageDetails(
  val headers: ImmutableList<ApiHeader>,
  val contentType: String?,
  val body: ApiBodyContent,
)

@Immutable
sealed interface ApiBodyContent {
  data object Empty : ApiBodyContent

  // size is the full body size, which is more than text holds when truncated. Revealed budget data
  // isn't copyable, so it can't leave the app
  data class Text(
    val text: String,
    val size: Bytes,
    val truncated: Boolean,
    val copyable: Boolean = true,
  ) : ApiBodyContent

  // Kept but not shown as text, e.g. protobuf
  data class Binary(val size: Bytes) : ApiBodyContent

  // Never stored, e.g. streamed file uploads and non-text responses
  data class NotStored(val size: Bytes?) : ApiBodyContent
}

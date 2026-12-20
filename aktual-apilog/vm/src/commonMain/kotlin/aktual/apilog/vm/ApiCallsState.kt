package aktual.apilog.vm

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.datetime.LocalDateTime

@Immutable
sealed interface ApiCallsState {
  data object Loading : ApiCallsState

  // totalCount counts every stored call, calls only the ones matching filters
  data class Loaded(
    val calls: ImmutableList<ApiCallItem>,
    val totalCount: Int,
    val isRecording: Boolean,
    val filters: ApiCallFilters,
  ) : ApiCallsState
}

@Immutable
data class ApiCallFilters(
  val clients: ImmutableSet<ApiClient> = persistentSetOf(),
  val outcomes: ImmutableSet<ApiCallOutcome> = persistentSetOf(),
  val query: String = "",
)

@Immutable
data class ApiCallItem(
  val id: ApiCallId,
  val client: ApiClient,
  val method: String,
  val endpoint: String,
  val time: LocalDateTime,
  val duration: Duration,
  val outcome: ApiCallOutcome,
  val statusCode: Int?,
)

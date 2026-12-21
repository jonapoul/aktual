package aktual.apilog.vm

import aktual.apilog.ApiClient
import aktual.core.model.Bytes
import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDateTime

@Immutable
sealed interface ApiStatsState {
  data object Loading : ApiStatsState

  data class Loaded(
    val endpoints: ImmutableList<EndpointStatsItem>,
    val range: StatsRange,
    val sort: StatsSort,
    val descending: Boolean,
  ) : ApiStatsState
}

enum class StatsRange {
  LastHour,
  LastDay,
  AllTime,
}

enum class StatsSort {
  Calls,
  SuccessRate,
  Median,
  P95,
  Max,
  LastCalled,
  Data,
}

@Immutable
data class EndpointStatsItem(
  val client: ApiClient,
  val method: String,
  val endpoint: String,
  val count: Int,
  // 0 to 1
  val successRate: Float,
  val medianDuration: Duration,
  val p95Duration: Duration,
  val maxDuration: Duration,
  val lastCalled: LocalDateTime,
  val totalBytes: Bytes,
)

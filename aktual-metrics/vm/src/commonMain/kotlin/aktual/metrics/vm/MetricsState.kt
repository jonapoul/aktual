package aktual.metrics.vm

import aktual.api.model.metrics.GetMetricsResponse.Memory
import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Instant

@Immutable
sealed interface MetricsState {
  value object Loading : MetricsState

  value object Disconnected : MetricsState

  value class Failure(val cause: String) : MetricsState

  value class Success(val memory: Memory, val uptime: Duration, val lastUpdate: Instant) :
    MetricsState
}

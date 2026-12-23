package aktual.api.client

import aktual.api.model.metrics.GetMetricsResponse

fun interface MetricsApi {
  suspend fun getMetrics(): GetMetricsResponse
}

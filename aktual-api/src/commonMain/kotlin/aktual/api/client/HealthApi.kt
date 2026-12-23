package aktual.api.client

import aktual.api.model.health.GetHealthResponse

fun interface HealthApi {
  suspend fun getHealth(): GetHealthResponse
}

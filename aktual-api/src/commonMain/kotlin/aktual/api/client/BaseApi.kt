package aktual.api.client

import aktual.api.model.base.InfoResponse

fun interface BaseApi {
  suspend fun fetchInfo(): InfoResponse
}

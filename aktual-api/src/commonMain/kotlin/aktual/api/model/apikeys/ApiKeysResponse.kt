package aktual.api.model.apikeys

import aktual.api.model.account.FailureReason

sealed interface ApiKeysResponse<out T> {
  value class Success<T>(val data: T) : ApiKeysResponse<T>

  value class Failed(val reason: FailureReason?) : ApiKeysResponse<Nothing>

  // The server didn't reply with JSON, so likely doesn't have these endpoints
  value object Unsupported : ApiKeysResponse<Nothing>
}

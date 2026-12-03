package aktual.api.model.admin

import aktual.api.model.account.FailureReason

sealed interface AdminResponse<out T> {
  data class Success<T>(val data: T) : AdminResponse<T>

  data class Failed(val reason: FailureReason?) : AdminResponse<Nothing>

  // The server didn't reply with JSON, so likely doesn't have these endpoints
  data object Unsupported : AdminResponse<Nothing>
}

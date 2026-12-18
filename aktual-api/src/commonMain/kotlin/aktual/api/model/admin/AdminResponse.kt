package aktual.api.model.admin

import aktual.api.model.account.FailureReason

sealed interface AdminResponse<out T> {
  value class Success<T>(val data: T) : AdminResponse<T>

  value class Failed(val reason: FailureReason?) : AdminResponse<Nothing>

  // The server didn't reply with JSON, so likely doesn't have these endpoints
  value object Unsupported : AdminResponse<Nothing>
}

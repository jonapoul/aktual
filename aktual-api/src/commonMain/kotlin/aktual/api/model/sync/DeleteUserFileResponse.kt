package aktual.api.model.sync

import aktual.api.model.account.FailureReason
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface DeleteUserFileResponse {
  @Serializable
  value class Success(@SerialName("status") val status: String) : DeleteUserFileResponse

  @Serializable
  value class Failure(
    @SerialName("status") val status: String,
    @SerialName("reason") val reason: FailureReason,
    @SerialName("details") val details: String?,
  ) : DeleteUserFileResponse
}

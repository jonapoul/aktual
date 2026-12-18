package aktual.api.model.sync

import aktual.api.model.account.FailureReason
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface GetUserFileInfoResponse {
  @Serializable
  value class Success(@SerialName("data") val data: UserFile) : GetUserFileInfoResponse

  @Serializable
  value class Failure(
    @SerialName("reason") val reason: FailureReason,
    @SerialName("details") val details: String? = null,
  ) : GetUserFileInfoResponse
}

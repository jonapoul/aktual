package aktual.api.model.account

import aktual.core.model.LoginMethod
import aktual.core.model.UserId
import aktual.core.model.UserRole
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface ValidateResponse {
  @Serializable value class Success(@SerialName("data") val data: Data) : ValidateResponse

  @Serializable
  value class Failure(@SerialName("reason") val reason: FailureReason) : ValidateResponse

  @Serializable
  value class Data(
    @SerialName("loginMethod") val loginMethod: LoginMethod,
    @SerialName("userName") val userName: String? = null,
    @SerialName("permission") val permission: UserRole? = null,
    @SerialName("userId") val userId: UserId? = null,
    @SerialName("displayName") val displayName: String? = null,
    @SerialName("passwordNeedsUpgrade") val passwordNeedsUpgrade: Boolean = false,
  )
}

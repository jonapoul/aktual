package aktual.api.model.account

import aktual.api.model.internal.LoginResponseDataSerializer
import aktual.core.model.Token
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface LoginResponse {
  @Serializable value class Success(@SerialName("data") val data: Data) : LoginResponse

  @Serializable value class Failure(@SerialName("reason") val reason: FailureReason) : LoginResponse

  @Serializable(LoginResponseDataSerializer::class)
  sealed interface Data {
    val token: Token?

    @Serializable value class Valid(@SerialName("token") override val token: Token) : Data

    @Serializable value class Invalid(@SerialName("token") override val token: Token? = null) : Data

    @Serializable
    value class Redirect(
      @SerialName("returnUrl") val returnUrl: String,
      @SerialName("token") override val token: Token? = null,
    ) : Data
  }
}

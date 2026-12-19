package aktual.api.model.account

import aktual.core.model.Token
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface BootstrapResponse {
  @Serializable value class Success(@SerialName("data") val data: Data) : BootstrapResponse

  @Serializable
  value class Failure(@SerialName("reason") val reason: FailureReason) : BootstrapResponse

  @Serializable value class Data(@SerialName("token") val token: Token)
}

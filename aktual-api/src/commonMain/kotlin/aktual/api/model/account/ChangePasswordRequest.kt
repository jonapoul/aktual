package aktual.api.model.account

import aktual.core.model.Password
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Servers before 26.11.0 ignore currentPassword
@Serializable
value class ChangePasswordRequest(
  @SerialName("password") val password: Password,
  @SerialName("currentPassword") val currentPassword: Password,
)

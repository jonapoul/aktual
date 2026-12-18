package aktual.api.model.sync

import aktual.core.model.KeyId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Only the key ID from /sync/user-get-key, which is null for an unencrypted file
@Serializable
value class UserKeyIdResponse(@SerialName("data") val data: Data) {
  @Serializable value class Data(@SerialName("id") val id: KeyId? = null)
}

package aktual.api.model.sync

import aktual.budget.encryption.Meta
import aktual.budget.model.BudgetId
import aktual.core.model.KeyId
import aktual.core.model.SerializableByteString
import aktual.core.model.UserId
import dev.zacsweers.redacted.annotations.Redacted
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserFile(
  @SerialName("deleted") val deleted: Int,
  @SerialName("fileId") val fileId: BudgetId,
  @SerialName("groupId") val groupId: String,
  @SerialName("name") val name: String,
  @SerialName("encryptKeyId") val encryptKeyId: KeyId? = null,
  @SerialName("owner") val owner: UserId? = null,
  @SerialName("encryptMeta") val encryptMeta: EncryptMeta? = null,
  @SerialName("usersWithAccess") val usersWithAccess: List<UserWithAccess> = emptyList(),
)

@Serializable
value class UserWithAccess(
  @SerialName("userId") val userId: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String? = null,
  @SerialName("owner") val isOwner: Boolean,
)

@Serializable
data class EncryptMeta(
  @SerialName("keyId") override val keyId: KeyId?,
  @SerialName("algorithm") override val algorithm: String,
  @Redacted @SerialName("iv") override val iv: SerializableByteString,
  @Redacted @SerialName("authTag") override val authTag: SerializableByteString,
) : Meta

package aktual.api.model.admin

import aktual.budget.model.BudgetId
import aktual.core.model.UserId
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** A user who can open a budget. */
@Serializable
value class UserAccess(
  @SerialName("userId") val userId: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String? = null,
  // The budget owner's ID, the same on every row
  @SerialName("owner") val ownerId: UserId? = null,
)

/** A user who could be given access to a budget, or is already. */
@Serializable
data class AccessUser(
  @SerialName("userId") val userId: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String? = null,
  @Serializable(IntBooleanSerializer::class)
  @SerialName("haveAccess")
  val hasAccess: Boolean = false,
  @Serializable(IntBooleanSerializer::class) @SerialName("owner") val isOwner: Boolean = false,
)

@Serializable
value class GrantAccessRequest(
  @SerialName("fileId") val fileId: BudgetId,
  @SerialName("userId") val userId: UserId,
)

@Serializable
value class TransferOwnershipRequest(
  @SerialName("fileId") val fileId: BudgetId,
  @SerialName("newUserId") val newUserId: UserId,
)

// SQLite hands the server 0 or 1, which it passes on as-is
internal object IntBooleanSerializer : KSerializer<Boolean> {
  override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("aktual.api.model.admin.IntBoolean", INT)

  override fun deserialize(decoder: Decoder): Boolean = decoder.decodeInt() != 0

  override fun serialize(encoder: Encoder, value: Boolean) = encoder.encodeInt(if (value) 1 else 0)
}

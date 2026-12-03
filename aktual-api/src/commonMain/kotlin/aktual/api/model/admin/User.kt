package aktual.api.model.admin

import aktual.core.model.PossibleRole
import kotlin.jvm.JvmInline
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@JvmInline
@Serializable
value class UserId(val value: String) {
  override fun toString(): String = value
}

@Serializable
data class User(
  @SerialName("id") val id: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String? = null,
  @SerialName("enabled") val isEnabled: Boolean,
  @SerialName("owner") val isOwner: Boolean,
  // Null for users made before actualbudget/actual#9710, when servers ignored the role on create
  @SerialName("role") val role: PossibleRole? = null,
)

@Serializable
data class CreateUserRequest(
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String?,
  @SerialName("enabled") val isEnabled: Boolean,
  @SerialName("role") val role: PossibleRole,
)

@Serializable
data class UpdateUserRequest(
  @SerialName("id") val id: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String?,
  @SerialName("enabled") val isEnabled: Boolean,
  @SerialName("role") val role: PossibleRole,
)

@Serializable data class DeleteUsersRequest(@SerialName("ids") val ids: List<UserId>)

@Serializable
data class DeleteUsersData(@SerialName("someDeletionsFailed") val someDeletionsFailed: Boolean)

// What create and update reply with
@Serializable data class UserIdData(@SerialName("id") val id: UserId)

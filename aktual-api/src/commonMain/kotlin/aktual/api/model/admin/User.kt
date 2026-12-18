package aktual.api.model.admin

import aktual.core.model.UserId
import aktual.core.model.UserRole
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
  @SerialName("id") val id: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String? = null,
  @SerialName("enabled") val isEnabled: Boolean,
  @SerialName("owner") val isOwner: Boolean,
  // Null for users made before actualbudget/actual#9710, when servers ignored the role on create
  @SerialName("role") val role: UserRole? = null,
)

@Serializable
value class CreateUserRequest(
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String?,
  @SerialName("enabled") val isEnabled: Boolean,
  @SerialName("role") val role: UserRole,
)

@Serializable
value class UpdateUserRequest(
  @SerialName("id") val id: UserId,
  @SerialName("userName") val userName: String,
  @SerialName("displayName") val displayName: String?,
  @SerialName("enabled") val isEnabled: Boolean,
  @SerialName("role") val role: UserRole,
)

@Serializable value class DeleteUsersRequest(@SerialName("ids") val ids: List<UserId>)

@Serializable
value class DeleteUsersData(@SerialName("someDeletionsFailed") val someDeletionsFailed: Boolean)

// What create and update reply with
@Serializable value class UserIdData(@SerialName("id") val id: UserId)

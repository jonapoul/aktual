package aktual.users.vm

import aktual.api.model.admin.UserId
import aktual.core.model.PossibleRole
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class UserItem(
  val id: UserId,
  val userName: String,
  val displayName: String?,
  // Null for users made on servers that ignored the role on create
  val role: PossibleRole?,
  val isEnabled: Boolean,
  val isOwner: Boolean,
  val isCurrentUser: Boolean,
)

@Immutable sealed interface UsersState

data object Loading : UsersState

// The server doesn't have the user admin endpoints
data object Unsupported : UsersState

@JvmInline value class Failure(val cause: String?) : UsersState

data object Empty : UsersState

@JvmInline value class Loaded(val users: ImmutableList<UserItem>) : UsersState

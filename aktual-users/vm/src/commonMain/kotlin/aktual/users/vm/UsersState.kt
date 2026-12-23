package aktual.users.vm

import aktual.api.model.account.FailureReason
import aktual.core.model.UserId
import aktual.core.model.UserRole
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class UserItem(
  val id: UserId,
  val userName: String,
  val displayName: String?,
  // Null for users made on servers that ignored the role on create
  val role: UserRole?,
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

@Immutable sealed interface UsersSheet

// A null user adds a new one
data class EditUser(
  val user: UserItem? = null,
  val isBusy: Boolean = false,
  val failure: ChangeFailure? = null,
) : UsersSheet

data class DeleteUser(
  val user: UserItem,
  val isBusy: Boolean = false,
  val failure: ChangeFailure? = null,
) : UsersSheet

// A null reason means the request didn't reach the server or it didn't say why
@JvmInline value class ChangeFailure(val reason: FailureReason?)

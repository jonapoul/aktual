package aktual.users.vm

import aktual.core.model.UserId
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class AccessItem(
  val id: UserId,
  val userName: String,
  val displayName: String?,
  val isOwner: Boolean,
  val isCurrentUser: Boolean,
)

@Immutable sealed interface UserAccessState

value object AccessLoading : UserAccessState

// The server doesn't have the access endpoints
value object AccessUnsupported : UserAccessState

// The budget hasn't been uploaded, so there's nothing to share
value object AccessNotSynced : UserAccessState

@JvmInline value class AccessFailure(val cause: String?) : UserAccessState

// Owner first. The rest are the users who could be given access
value class AccessLoaded(
  val users: ImmutableList<AccessItem>,
  val available: ImmutableList<AccessItem>,
) : UserAccessState

@Immutable sealed interface UserAccessSheet

data class GrantAccess(
  val available: ImmutableList<AccessItem>,
  val busyId: UserId? = null,
  val failure: ChangeFailure? = null,
) : UserAccessSheet

data class RevokeAccess(
  val user: AccessItem,
  val isBusy: Boolean = false,
  val failure: ChangeFailure? = null,
) : UserAccessSheet

data class TransferOwnership(
  val candidates: ImmutableList<AccessItem>,
  // Owners who aren't admins can't open the budget or manage its access once it's someone else's
  val losesAccess: Boolean,
  val selectedId: UserId? = null,
  val isBusy: Boolean = false,
  val failure: ChangeFailure? = null,
) : UserAccessSheet

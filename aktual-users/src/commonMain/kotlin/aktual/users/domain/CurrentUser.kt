package aktual.users.domain

import aktual.core.model.UserRole
import androidx.compose.runtime.Immutable

// The signed-in user, from /account/validate and /account/needs-bootstrap
@Immutable
data class CurrentUser(
  val userId: String,
  val userName: String?,
  val displayName: String?,
  val role: UserRole,
  // Only OpenID servers support more than one user
  val isMultiUser: Boolean,
) {
  val isAdmin: Boolean
    get() = role == Admin

  val canManageUsers: Boolean
    get() = isMultiUser && isAdmin
}

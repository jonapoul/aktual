package aktual.users.domain

import aktual.core.model.LoginMethod
import aktual.core.model.UserId
import aktual.core.model.UserRole
import androidx.compose.runtime.Immutable

// The signed-in user, from /account/validate and /account/needs-bootstrap
@Immutable
data class CurrentUser(
  val userId: UserId,
  val userName: String?,
  val displayName: String?,
  val role: UserRole,
  // Only OpenID servers support more than one user
  val isMultiUser: Boolean,
  // How this session was opened
  val loginMethod: LoginMethod,
  // The server still stores the password with the legacy hash. Logging in again upgrades it
  val passwordNeedsUpgrade: Boolean = false,
) {
  val isAdmin: Boolean
    get() = role == Admin

  val canManageUsers: Boolean
    get() = isMultiUser && isAdmin

  // The server refuses it for sessions opened any other way
  val canChangePassword: Boolean
    get() = isAdmin && loginMethod == Password
}

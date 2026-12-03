package aktual.api.model.account

import kotlinx.serialization.Serializable

/**
 * See validateSession() in
 * https://github.com/actualbudget/actual/blob/master/packages/sync-server/src/util/validate-user.ts
 * and the /sync handler in packages/sync-server/src/app-sync.ts, and app-admin.ts for user admin
 */
@JvmInline
@Serializable
value class FailureReason(val reason: String) {
  companion object {
    val AlreadyBootstrapped = FailureReason("already-bootstrapped")
    val ApiKeyNotFound = FailureReason("api-key-not-found")
    val CannotFindUserToUpdate = FailureReason("cannot-find-user-to-update")
    val ClockDrift = FailureReason("clock-drift")
    val FileAccessDenied = FailureReason("file-access-denied")
    val FileNotFound = FailureReason("file-not-found")
    val Forbidden = FailureReason("forbidden")
    val InvalidApiKey = FailureReason("invalid-api-key")
    val InvalidPassword = FailureReason("invalid-password")
    val NotAdmin = FailureReason("not-admin")
    val NotAllDeleted = FailureReason("not-all-deleted")
    val RoleCantBeEmpty = FailureReason("role-cant-be-empty")
    val RoleDoesNotExist = FailureReason("role-does-not-exists")
    val TokenExpired = FailureReason("token-expired")
    val Unauthorized = FailureReason("unauthorized")
    val UserAlreadyExists = FailureReason("user-already-exists")
    val UserCantBeEmpty = FailureReason("user-cant-be-empty")
  }
}

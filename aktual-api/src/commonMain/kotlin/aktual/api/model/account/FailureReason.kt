package aktual.api.model.account

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * See validateSession() in
 * https://github.com/actualbudget/actual/blob/master/packages/sync-server/src/util/validate-user.ts
 * and the /sync handler in packages/sync-server/src/app-sync.ts, and app-admin.ts for user admin
 * and budget access
 */
@JvmInline
@Serializable
value class FailureReason(val reason: String) {
  companion object {
    val AlreadyBootstrapped = FailureReason("already-bootstrapped")
    val ApiKeyNotFound = FailureReason("api-key-not-found")
    val CannotFindUserToUpdate = FailureReason("cannot-find-user-to-update")
    val ClockDrift = FailureReason("clock-drift")
    val ConfigurationError = FailureReason("configuration-error")
    val FileAccessDenied = FailureReason("file-access-denied")
    val FileDenied = FailureReason("file-denied")
    val FileNotFound = FailureReason("file-not-found")
    val Forbidden = FailureReason("forbidden")
    val InvalidApiKey = FailureReason("invalid-api-key")
    val InvalidCurrentPassword = FailureReason("invalid-current-password")
    val InvalidFileId = FailureReason("invalid-file-id")
    val InvalidPassword = FailureReason("invalid-password")
    val InvalidReturnUrl = FailureReason("invalid-return-url")

    // What servers up to 26.12 send instead of InvalidReturnUrl
    val InvalidRedirectUrl = FailureReason("Invalid redirect URL")
    val NewUserNotFound = FailureReason("new-user-not-found")
    val NotAdmin = FailureReason("not-admin")
    val NotAllDeleted = FailureReason("not-all-deleted")
    val OpenIdEnforced = FailureReason("openid-enforced")
    val OpenIdNotConfigured = FailureReason("openid-not-configured")
    val OpenIdProviderUnreachable = FailureReason("openid-provider-unreachable")
    val OpenIdSetupFailed = FailureReason("openid-setup-failed")
    val RoleCantBeEmpty = FailureReason("role-cant-be-empty")
    val RoleDoesNotExist = FailureReason("role-does-not-exists")
    val TokenExpired = FailureReason("token-expired")
    val TooManyRequests = FailureReason("too-many-requests")
    val Unauthorized = FailureReason("unauthorized")
    val UserAlreadyExists = FailureReason("user-already-exists")
    val UserAlreadyHasAccess = FailureReason("user-already-have-access")
    val UserCantBeEmpty = FailureReason("user-cant-be-empty")
  }
}

package aktual.core.lock

import aktual.core.l10n.Res
import aktual.core.l10n.StringLookup
import aktual.core.l10n.app_lock_message
import aktual.di.AppScope
import aktual.log
import aktual.prefs.AppLockAuthenticator
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication

// Face ID or Touch ID, falling back to the device passcode
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class IosAppLockAuthenticator internal constructor(private val strings: StringLookup) :
  AppLockAuthenticator {
  var isPrompting: Boolean = false
    private set

  @OptIn(ExperimentalForeignApi::class)
  override fun isAvailable(): Boolean =
    LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error = null)

  override suspend fun authenticate(): Boolean {
    isPrompting = true
    return try {
      showPrompt()
    } finally {
      isPrompting = false
    }
  }

  @OptIn(ExperimentalForeignApi::class)
  private suspend fun showPrompt(): Boolean {
    val reason = strings[Res.string.app_lock_message]
    // A context stays unlocked once used, so each prompt needs a new one
    val context = LAContext()
    return suspendCancellableCoroutine { continuation ->
      continuation.invokeOnCancellation { context.invalidate() }
      context.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, localizedReason = reason) {
        success,
        error ->
        if (error != null) log.d { "Not unlocked: ${error.localizedDescription}" }
        continuation.resume(success)
      }
    }
  }
}

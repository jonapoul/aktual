package aktual.app.ios

import aktual.app.nav.AppLockManager
import aktual.core.lock.IosAppLockAuthenticator
import aktual.core.model.ForegroundStateHolder
import aktual.di.AppCoroutineScope
import aktual.di.AppScope
import aktual.prefs.SecurityPreferences
import aktual.prefs.hideContentInAppSwitcher
import androidx.compose.runtime.Stable
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIViewController

/**
 * Locks the app and hides its contents as it moves between the foreground and background. Only use
 * it on the main thread.
 *
 * iOS makes the app inactive before backgrounding it, and also under the app switcher, Control
 * Center and system prompts. Returning goes through the foreground first, then active.
 */
@Inject
@Stable
@SingleIn(AppScope::class)
class IosAppLock
internal constructor(
  val manager: AppLockManager,
  private val authenticator: IosAppLockAuthenticator,
  private val foregroundState: ForegroundStateHolder,
  preferences: SecurityPreferences,
  scope: AppCoroutineScope,
) {
  private val cover = PrivacyCover()
  private var root: UIViewController? = null
  private var isUnlocking = false

  private val mutableIsActive = MutableStateFlow(value = false)
  val isActive: StateFlow<Boolean> = mutableIsActive.asStateFlow()

  // Hidden until the preferences load
  private val hideContent =
    preferences.hideContentInAppSwitcher().stateIn(scope, Eagerly, initialValue = true)

  /** Call once at launch, before the app becomes active. */
  fun start(root: UIViewController) {
    this.root = root
    observe(UIApplicationWillResignActiveNotification) {
      mutableIsActive.update { false }
      // Face ID makes the app inactive too, but there's no need to blank it out
      if (!authenticator.isPrompting) showCover()
    }
    // iOS takes the app switcher's picture straight after this
    observe(UIApplicationDidEnterBackgroundNotification) {
      showCover()
      manager.onBackground()
      foregroundState.update { false }
    }
    observe(UIApplicationWillEnterForegroundNotification) {
      manager.onForeground()
      foregroundState.update { true }
    }
    observe(UIApplicationDidBecomeActiveNotification) { mutableIsActive.update { true } }
  }

  /** Call once the app's contents are safe to show again. */
  fun hideCover() = cover.hide()

  /** File pickers and share sheets are on top of the app, so would show over the lock screen. */
  fun dismissSheets() {
    root?.presentedViewController?.dismissViewControllerAnimated(flag = false, completion = null)
  }

  suspend fun unlock() {
    if (isUnlocking) return
    isUnlocking = true
    try {
      // iOS refuses to show the prompt before then
      isActive.first { it }
      if (authenticator.isAvailable()) authenticate() else manager.onUnavailable()
    } finally {
      isUnlocking = false
    }
  }

  private suspend fun authenticate() {
    manager.onAuthenticationStarted()
    var isSuccess = false
    try {
      isSuccess = authenticator.authenticate()
    } finally {
      if (isSuccess) manager.onAuthenticated() else manager.onAuthenticationFailed()
    }
  }

  private fun showCover() {
    if (hideContent.value) root?.view?.window?.let(cover::show)
  }

  // No queue, so it runs before iOS carries on
  private fun observe(name: String?, action: () -> Unit) {
    NSNotificationCenter.defaultCenter.addObserverForName(name, `object` = null, queue = null) {
      action()
    }
  }
}

package aktual.core.appicon

import aktual.core.utils.CoroutineContexts
import aktual.di.AppScope
import aktual.log
import aktual.prefs.AppIcon
import aktual.prefs.AppIconController
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName

// iOS remembers the icon. The app's asset catalog needs an icon set named after each entry except
// Default, which is the main icon
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class IosAppIconController internal constructor(private val contexts: CoroutineContexts) :
  AppIconController {
  private val mutableCurrent = MutableStateFlow(currentIcon())
  override val current: StateFlow<AppIcon> = mutableCurrent.asStateFlow()

  override suspend fun set(icon: AppIcon) =
    withContext(contexts.main) {
      if (icon == current.value) return@withContext
      val error = setAlternateIcon(icon.name.takeIf { icon != Default })
      if (error == null) {
        mutableCurrent.update { icon }
      } else {
        log.w { "Failed setting icon to $icon: ${error.localizedDescription}" }
      }
    }

  private suspend fun setAlternateIcon(name: String?): NSError? =
    suspendCancellableCoroutine { continuation ->
      UIApplication.sharedApplication.setAlternateIconName(name) { continuation.resume(it) }
    }

  private fun currentIcon(): AppIcon {
    val name = UIApplication.sharedApplication.alternateIconName
    return AppIcon.entries.firstOrNull { it.name == name } ?: Default
  }
}

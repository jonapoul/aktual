package aktual.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject

@Composable
actual fun rememberLocationPermissionRequest(
  openSettingsIfBlocked: Boolean,
  onResult: (Boolean) -> Unit,
): () -> Unit {
  val currentOnResult by rememberUpdatedState(onResult)
  val request = remember { LocationPermissionRequest { currentOnResult(it) } }
  DisposableEffect(request) { onDispose(request::stop) }
  return { request.start(openSettingsIfBlocked) }
}

// iOS only shows its prompt once. After that the answer can only change in the settings app
private class LocationPermissionRequest(private val onResult: (Boolean) -> Unit) :
  NSObject(), CLLocationManagerDelegateProtocol {
  private val manager = CLLocationManager()
  private var isWaiting = false

  fun start(openSettingsIfBlocked: Boolean) {
    val status = manager.authorizationStatus
    when {
      status == kCLAuthorizationStatusNotDetermined -> {
        isWaiting = true
        manager.delegate = this
        manager.requestWhenInUseAuthorization()
      }
      !isGranted() && openSettingsIfBlocked -> openSettings()
      else -> onResult(isGranted())
    }
  }

  fun stop() {
    isWaiting = false
    manager.delegate = null
  }

  // Also called with the current status as soon as the delegate is set
  override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
    if (!isWaiting || manager.authorizationStatus == kCLAuthorizationStatusNotDetermined) return
    stop()
    onResult(isGranted())
  }

  private fun isGranted(): Boolean =
    when (manager.authorizationStatus) {
      kCLAuthorizationStatusAuthorizedAlways,
      kCLAuthorizationStatusAuthorizedWhenInUse -> true
      else -> false
    }

  // Doesn't wait for an answer: iOS says nothing if the user comes back without changing it
  private fun openSettings() {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString)
    if (url != null) {
      UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), completionHandler = null)
    }
    onResult(false)
  }
}

package aktual.core.location

import aktual.core.model.Coordinates
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.LocationProvider
import aktual.di.AppScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import kotlin.time.Duration.Companion.seconds
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.Foundation.NSError
import platform.darwin.NSObject

@ContributesBinding(AppScope::class)
class IosLocationProvider internal constructor(private val contexts: CoroutineContexts) :
  LocationProvider {
  override val isSupported: Boolean = true

  override fun hasPermission(): Boolean =
    when (CLLocationManager().authorizationStatus) {
      kCLAuthorizationStatusAuthorizedAlways,
      kCLAuthorizationStatusAuthorizedWhenInUse -> true
      else -> false
    }

  // The manager calls its delegate on the thread it was created on, which needs a run loop
  override suspend fun currentLocation(): Coordinates? =
    withContext(contexts.main) {
      if (!hasPermission()) return@withContext null
      val manager = CLLocationManager()
      val delegate = Delegate()
      manager.delegate = delegate
      manager.requestLocation()
      try {
        withTimeoutOrNull(TIMEOUT) { delegate.result.await() }
      } finally {
        // Also keeps the delegate alive until now, since the manager only holds a weak reference
        manager.stopUpdatingLocation()
        manager.delegate = null
        delegate.result.cancel()
      }
    }

  private class Delegate : NSObject(), CLLocationManagerDelegateProtocol {
    val result = CompletableDeferred<Coordinates?>()

    @OptIn(ExperimentalForeignApi::class)
    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
      val location = didUpdateLocations.lastOrNull() as? CLLocation
      result.complete(
        location?.coordinate?.useContents { Coordinates.orNull(latitude, longitude) },
      )
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
      log.w { "Failed finding location: ${didFailWithError.localizedDescription}" }
      result.complete(null)
    }
  }

  private companion object {
    val TIMEOUT = 15.seconds
  }
}

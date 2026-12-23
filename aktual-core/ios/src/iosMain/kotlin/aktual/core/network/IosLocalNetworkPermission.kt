package aktual.core.network

import aktual.core.model.ServerUrl
import aktual.core.utils.LocalNetworkPermission
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding

// iOS asks by itself the first time the app connects to a local address, and has no way to check
// the answer
@ContributesBinding(AppScope::class)
class IosLocalNetworkPermission internal constructor() : LocalNetworkPermission {
  override fun isGranted(): Boolean = true

  override suspend fun isRequiredFor(url: ServerUrl): Boolean = false

  override suspend fun isRequiredForHost(host: String): Boolean = false
}

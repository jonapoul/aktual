package aktual.app.ios

import aktual.core.model.BuildConfig
import aktual.core.openid.IosOpenIdRedirects
import aktual.di.AppGraph
import aktual.di.AppScope
import aktual.di.RunLevelInitialiser
import aktual.di.RunLevelState
import aktual.logging.LogStorage
import dev.zacsweers.metro.DependencyGraph
import kotlin.time.Clock

@DependencyGraph(AppScope::class)
interface IosAppGraph : AppGraph {
  val appLock: IosAppLock
  val buildConfig: BuildConfig
  val clock: Clock
  val logStorage: LogStorage
  val initialiser: RunLevelInitialiser
  val openIdRedirects: IosOpenIdRedirects
  val runLevelState: RunLevelState
}

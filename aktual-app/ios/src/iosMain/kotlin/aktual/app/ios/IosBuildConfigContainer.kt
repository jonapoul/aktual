package aktual.app.ios

import aktual.core.model.BuildConfig
import aktual.core.model.RELEASE_BUILD_TYPE
import aktual.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlin.experimental.ExperimentalNativeApi

@BindingContainer
@ContributesTo(AppScope::class)
object IosBuildConfigContainer {
  @Provides
  @SingleIn(AppScope::class)
  @OptIn(ExperimentalNativeApi::class)
  fun buildConfig(): BuildConfig {
    val isDebug = Platform.isDebugBinary
    return aktual.app.di.buildConfig(
      isDebug = isDebug,
      buildType = if (isDebug) "debug" else RELEASE_BUILD_TYPE,
    )
  }
}

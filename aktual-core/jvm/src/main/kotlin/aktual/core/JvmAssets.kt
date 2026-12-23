package aktual.core

import aktual.core.utils.Assets
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import okio.Source
import okio.source

@ContributesBinding(AppScope::class)
class JvmAssets : Assets {
  // Without the /, it looks relative to the class's package. With /, it looks at the classpath root
  override fun open(name: String): Source =
    javaClass.getResourceAsStream("/$name")?.source()
      ?: error("Failed to load '$name' from resources")
}

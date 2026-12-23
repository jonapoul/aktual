package aktual.core

import aktual.core.utils.Assets
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.Source
import platform.Foundation.NSBundle

@ContributesBinding(AppScope::class)
class IosAssets internal constructor() : Assets {
  override fun open(name: String): Source {
    val path =
      NSBundle.mainBundle.pathForResource(name, ofType = null)
        ?: error("Failed to load '$name' from the app bundle")
    return FileSystem.SYSTEM.source(path.toPath())
  }
}

package aktual.core

import aktual.core.utils.AppDirectory
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

// Included in the user's backups, and unlike Documents never shown in the Files app
@ContributesBinding(AppScope::class)
object IosAppDirectory : AppDirectory {
  override fun get(): Path {
    val directories =
      NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
    return (directories.first() as String).toPath() / "aktual"
  }
}

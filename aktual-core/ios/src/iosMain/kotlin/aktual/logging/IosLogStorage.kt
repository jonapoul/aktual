package aktual.logging

import aktual.core.utils.AppDirectory
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import okio.Path

@ContributesBinding(AppScope::class)
class IosLogStorage internal constructor(private val directory: AppDirectory) : LogStorage {
  override fun directory(): Path = directory / "logs"
}

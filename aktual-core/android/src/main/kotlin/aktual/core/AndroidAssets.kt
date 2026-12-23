package aktual.core

import aktual.core.utils.Assets
import aktual.di.AppScope
import android.content.Context
import dev.zacsweers.metro.ContributesBinding
import okio.Source
import okio.source

@ContributesBinding(AppScope::class)
class AndroidAssets internal constructor(private val context: Context) : Assets {
  override fun open(name: String): Source = context.assets.open(name).source()
}

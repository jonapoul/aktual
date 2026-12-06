package aktual.di

import aktual.core.utils.CoroutineContexts
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers

@BindingContainer
@ContributesTo(AppScope::class)
object CoroutineContainer {
  @Provides
  @SingleIn(AppScope::class)
  fun contexts(): CoroutineContexts = DefaultCoroutineContexts()
}

@Suppress("InjectDispatcher")
private class DefaultCoroutineContexts : CoroutineContexts {
  override val main = Dispatchers.Main
  override val io = Dispatchers.IO
  override val default = Dispatchers.Default
  override val unconfined = Dispatchers.Unconfined
}

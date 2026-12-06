package aktual.di

import aktual.core.utils.InfiniteLoopController
import aktual.core.utils.LoopController
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.ContributesTo

@BindingContainer
@ContributesTo(AppScope::class)
interface LoopControllerContainer {
  @Binds val InfiniteLoopController.loopController: LoopController
}

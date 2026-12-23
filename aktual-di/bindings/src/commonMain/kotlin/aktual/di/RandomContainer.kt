package aktual.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlin.random.Random

@BindingContainer
@ContributesTo(AppScope::class)
object RandomContainer {
  @Provides @SingleIn(AppScope::class) fun random(): Random = secureRandom()
}

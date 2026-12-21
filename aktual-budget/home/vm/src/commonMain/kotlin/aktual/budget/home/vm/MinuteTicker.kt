package aktual.budget.home.vm

import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

// The time now, then again every minute, so relative times don't go stale while the screen is open
fun interface MinuteTicker {
  fun observe(): Flow<Instant>

  @ContributesBinding(AppScope::class)
  class System internal constructor(private val clock: Clock) : MinuteTicker {
    override fun observe(): Flow<Instant> = flow {
      while (true) {
        emit(clock.now())
        delay(1.minutes)
      }
    }
  }
}

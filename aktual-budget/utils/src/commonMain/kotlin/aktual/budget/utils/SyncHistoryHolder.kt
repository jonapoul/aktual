package aktual.budget.utils

import aktual.budget.model.SyncFailure
import aktual.budget.model.SyncHistory
import aktual.budget.model.SyncState
import aktual.core.model.StateHolder
import aktual.di.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlinx.coroutines.flow.update

@Inject
@SingleIn(AppScope::class)
class SyncHistoryHolder(private val clock: Clock) : StateHolder<SyncHistory>(SyncHistory()) {
  fun recordSuccess() = update { previous -> previous.copy(lastSuccess = clock.now()) }

  fun recordFailure(reason: SyncState.Failure) = update { previous ->
    previous.copy(lastFailure = SyncFailure(reason, clock.now()))
  }

  fun clear() = update { SyncHistory() }
}

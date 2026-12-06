package aktual.users.domain

import aktual.core.model.StateHolder
import aktual.di.BudgetScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.update

/**
 * Counts ownership transfers of the open budget. Nothing stores the owner locally, so anything that
 * depends on it watches this to ask the server again.
 */
@Inject
@SingleIn(BudgetScope::class)
class OwnershipChanges : StateHolder<Int>(initialState = 0) {
  fun onTransferred() = update { it + 1 }
}

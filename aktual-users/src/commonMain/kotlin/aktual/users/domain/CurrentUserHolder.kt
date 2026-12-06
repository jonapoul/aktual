package aktual.users.domain

import aktual.core.model.StateHolder
import aktual.di.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Null when logged out, before the server answers, or for API key sessions. App-scoped so budget
 * screens can read it too, since [aktual.di.BudgetScope] can't see logged-in bindings
 */
@Inject
@SingleIn(AppScope::class)
class CurrentUserHolder : StateHolder<CurrentUser?>(initialState = null)

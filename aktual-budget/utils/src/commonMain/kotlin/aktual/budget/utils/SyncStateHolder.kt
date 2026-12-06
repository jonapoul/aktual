package aktual.budget.utils

import aktual.budget.model.SyncState
import aktual.core.model.StateHolder
import aktual.di.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@Inject @SingleIn(AppScope::class) class SyncStateHolder : StateHolder<SyncState>(Inactive)

package aktual.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job

// Each scope's CoroutineScope is a child of its parent's. AktualGraph cancels it when its graph
// closes

@BindingContainer
@ContributesTo(AppScope::class)
object AppCoroutineBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun scope(): AppCoroutineScope = AppCoroutineScope(MainScope())

  @Provides fun viewModelContext(): ViewModelContext = Default
}

@BindingContainer
@ContributesTo(ServerChosenScope::class)
object ServerChosenCoroutineBindings {
  @Provides
  @SingleIn(ServerChosenScope::class)
  fun scope(parent: AppCoroutineScope): ServerChosenCoroutineScope =
    ServerChosenCoroutineScope(parent.childScope())
}

@BindingContainer
@ContributesTo(LoggedInScope::class)
object LoggedInCoroutineBindings {
  @Provides
  @SingleIn(LoggedInScope::class)
  fun scope(parent: ServerChosenCoroutineScope): LoggedInCoroutineScope =
    LoggedInCoroutineScope(parent.childScope())
}

@BindingContainer
@ContributesTo(BudgetScope::class)
object BudgetCoroutineBindings {
  @Provides
  @SingleIn(BudgetScope::class)
  fun scope(parent: AppCoroutineScope): BudgetCoroutineScope =
    BudgetCoroutineScope(parent.childScope())
}

private fun CoroutineScope.childScope(): CoroutineScope =
  CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))

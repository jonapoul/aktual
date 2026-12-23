package aktual.test

import aktual.di.AktualGraph
import aktual.di.AppGraph
import aktual.di.BudgetGraph
import aktual.di.LoggedInGraph
import aktual.di.RunLevelState
import aktual.di.ServerChosenGraph
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

// Only the budget level can be open
class FakeRunLevelState(var budgetGraph: BudgetGraph? = null) : RunLevelState {
  @Suppress("UNCHECKED_CAST")
  override fun <G : AktualGraph> get(type: KClass<G>): G? =
    if (type == BudgetGraph::class) budgetGraph as G? else null

  override fun budget(): Flow<BudgetGraph?> = flowOf(budgetGraph)

  override fun viewModelFactory(): Flow<MetroViewModelFactory> = error("Unused")

  override fun all(): Flow<List<AktualGraph>> = error("Unused")

  override fun app(): Flow<AppGraph> = error("Unused")

  override fun serverChosen(): Flow<ServerChosenGraph?> = error("Unused")

  override fun loggedIn(): Flow<LoggedInGraph?> = error("Unused")
}

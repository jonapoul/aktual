package aktual.test

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.budget.utils.BudgetUploader
import aktual.core.model.BudgetServer
import aktual.core.model.Token
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetGraph
import aktual.di.LoggedInCoroutineScope
import aktual.di.LoggedInGraph
import androidx.lifecycle.ViewModel
import dev.zacsweers.metro.CloseableGraph
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlin.reflect.KClass

class FakeBudgetGraph(
  override val id: BudgetId = BudgetId("abc-123"),
  override val localPreferences: BudgetLocalPreferences = TestBudgetLocalPreferences(DbMetadata()),
  override val uploader: BudgetUploader = BudgetUploader { error("Unused") },
) : BudgetGraph, UnusedViewModels {
  override val server: BudgetServer = None
  override val budgetSync: BudgetSync = TestBudgetSync()
  override val coroutineScope: BudgetCoroutineScope
    get() = error("Unused")
}

class FakeLoggedInGraph(override val token: Token) : LoggedInGraph, UnusedViewModels {
  override val coroutineScope: LoggedInCoroutineScope
    get() = error("Unused")
}

private interface UnusedViewModels : ViewModelGraph, CloseableGraph {
  override val metroViewModelFactory: MetroViewModelFactory
    get() = error("Unused")

  override val viewModelProviders: Map<KClass<out ViewModel>, () -> ViewModel>
    get() = emptyMap()

  override val assistedFactoryProviders: Map<KClass<out ViewModel>, () -> ViewModelAssistedFactory>
    get() = emptyMap()

  override val manualAssistedFactoryProviders:
    Map<KClass<out ManualViewModelAssistedFactory>, () -> ManualViewModelAssistedFactory>
    get() = emptyMap()

  override fun close() = Unit
}

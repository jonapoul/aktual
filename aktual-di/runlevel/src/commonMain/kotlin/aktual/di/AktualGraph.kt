package aktual.di

import dev.zacsweers.metro.CloseableGraph
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.OnGraphClose
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel

sealed interface AktualGraph : ViewModelGraph, CloseableGraph, Comparable<AktualGraph> {
  val coroutineScope: CoroutineScope

  @Multibinds(allowEmpty = true) val accessors: Map<KClass<out Any>, Accessor>

  @Suppress("UNCHECKED_CAST")
  operator fun <T : Any> get(klass: KClass<out T>): T =
    requireNotNull(accessors[klass]?.invoke() as? T) {
      "No accessor registered for $klass in $this"
    }

  override fun compareTo(other: AktualGraph): Int = runLevelIndex.compareTo(other.runLevelIndex)

  @OnGraphClose fun cancelCoroutineScope() = coroutineScope.cancel()
}

private val AktualGraph.runLevelIndex: Int
  get() =
    when (this) {
      is AppGraph -> 0
      is ServerChosenGraph -> 1
      is LoggedInGraph -> 2
      is BudgetGraph -> 3
    }

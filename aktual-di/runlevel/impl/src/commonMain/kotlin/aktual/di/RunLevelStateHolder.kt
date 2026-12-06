package aktual.di

import aktual.budget.db.SqlDriverFactory
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.core.model.BudgetServer
import aktual.core.model.ServerUrl
import aktual.core.model.StateHolder
import aktual.core.model.Token
import aktual.core.model.urlOrNull
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding<RunLevelController>())
@ContributesBinding(AppScope::class, binding<RunLevelState>())
class RunLevelStateHolder internal constructor(private val driverFactory: SqlDriverFactory) :
  StateHolder<List<AktualGraph>>(initialState = emptyList()),
  Closeable,
  RunLevelState,
  RunLevelController {
  override fun viewModelFactory(): Flow<MetroViewModelFactory> = mapNotNull { levels ->
    levels.takeIf { it.isNotEmpty() }?.let(::RunLevelViewModelFactory)
  }
    .distinctUntilChanged()

  @Suppress("UNCHECKED_CAST")
  override fun <G : AktualGraph> get(type: KClass<G>): G? =
    value.firstOrNull(type::isInstance) as? G

  private inline fun <reified G : AktualGraph> observeNullable(): Flow<G?> = map { levels ->
    levels.filterIsInstance<G>().singleOrNull()
  }
    .distinctUntilChanged()

  override fun all(): Flow<List<AktualGraph>> = this

  override fun app(): Flow<AppGraph> = map { levels ->
    levels.filterIsInstance<AppGraph>().single()
  }
    .distinctUntilChanged()

  override fun serverChosen(): Flow<ServerChosenGraph?> = observeNullable<ServerChosenGraph>()

  override fun loggedIn(): Flow<LoggedInGraph?> = observeNullable<LoggedInGraph>()

  override fun budget(): Flow<BudgetGraph?> = observeNullable<BudgetGraph>()

  override fun init(graphs: List<AktualGraph>) {
    assertAllDistinct(graphs)
    graphs.forEach { it.initialize() }
    closeAll(value)
    update { graphs.sorted() }
  }

  override fun onServerChosen(url: ServerUrl): ServerChosenGraph {
    val serverChosenGraph = value[AppGraph::class].serverChosenGraphFactory.create(url)
    serverChosenGraph.initialize()
    // Replace any existing server-chosen level (and everything below it) so re-entering this level
    // - e.g. logging out and back in - doesn't stack a second graph of the same type
    update { levels ->
      (levels.popTo<AppGraph>() + serverChosenGraph).also(::assertAllDistinct).sorted()
    }
    return serverChosenGraph
  }

  override fun onLoggedIn(token: Token): LoggedInGraph {
    val loggedInGraph = value[ServerChosenGraph::class].loggedInGraphFactory.create(token)
    loggedInGraph.initialize()
    update { levels ->
      (levels.popTo<ServerChosenGraph>() + loggedInGraph).also(::assertAllDistinct).sorted()
    }
    return loggedInGraph
  }

  override fun onBudget(id: BudgetId, metadata: DbMetadata): BudgetGraph {
    val server =
      BudgetServer.Remote(
        url = value[ServerChosenGraph::class].url,
        token = value[LoggedInGraph::class].token,
      )
    // Replace any currently-open budget so switching budgets doesn't stack a second BudgetGraph
    return openBudget(id, metadata, server) { levels -> levels.popTo<LoggedInGraph>() }
  }

  override fun onOfflineBudget(id: BudgetId, metadata: DbMetadata): BudgetGraph =
    openBudget(id, metadata, None) { levels -> levels.popTo<AppGraph>() }

  private inline fun openBudget(
    id: BudgetId,
    metadata: DbMetadata,
    server: BudgetServer,
    crossinline parents: (List<AktualGraph>) -> List<AktualGraph>,
  ): BudgetGraph {
    val driver = driverFactory.create(id, server.urlOrNull)
    val budgetGraph = value[AppGraph::class].budgetGraphFactory.create(id, server, metadata, driver)
    budgetGraph.initialize()
    update { levels -> (parents(levels) + budgetGraph).also(::assertAllDistinct).sorted() }
    return budgetGraph
  }

  override fun onBudgetClosed() = update { levels ->
    closeAll(levels.filterIsInstance<BudgetGraph>())
    levels.filterNot { it is BudgetGraph }.sorted()
  }

  override fun onLoggedOut() = update { levels -> levels.popTo<ServerChosenGraph>().sorted() }

  override fun onServerCleared() = update { levels -> levels.popTo<AppGraph>().sorted() }

  override fun close() {
    update { levels ->
      closeAll(levels.asReversed())
      emptyList()
    }
  }

  private inline fun <reified G : AktualGraph> List<AktualGraph>.popTo(): List<AktualGraph> {
    val keepIndex = indexOfFirst { it is G }
    require(keepIndex >= 0) { "Level ${G::class.qualifiedName} not found in $this" }
    closeAll(drop(keepIndex + 1).asReversed())
    return take(keepIndex + 1)
  }

  private fun closeAll(levels: List<AktualGraph>) = levels.forEach { it.close() }

  private fun assertAllDistinct(levels: List<AktualGraph>) {
    val distinct = levels.distinctBy { it::class }
    require(levels.size == distinct.size) {
      "Found multiple run levels of the same type: levels=$levels distinct=$distinct"
    }
  }

  @Suppress("UNCHECKED_CAST")
  private operator fun <G : AktualGraph> List<AktualGraph>.get(type: KClass<G>): G =
    single { type.isInstance(it) } as G
}

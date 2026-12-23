package aktual.test

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.di.AktualGraph
import aktual.di.BudgetGraph
import aktual.di.LoggedInGraph
import aktual.di.RunLevelController
import aktual.di.ServerChosenGraph

class FakeRunLevelController(
  private val budgetGraph: BudgetGraph = FakeBudgetGraph(),
) : RunLevelController {
  val logins = mutableListOf<Token>()
  val openedBudgets = mutableListOf<BudgetId>()
  var logOuts = 0
  var serverClears = 0

  override fun onLoggedIn(token: Token): LoggedInGraph {
    logins += token
    return FakeLoggedInGraph(token)
  }

  override fun onBudget(id: BudgetId, metadata: DbMetadata): BudgetGraph {
    openedBudgets += id
    return budgetGraph
  }

  override fun onLoggedOut() {
    logOuts++
  }

  override fun onServerCleared() {
    serverClears++
  }

  override fun init(graphs: List<AktualGraph>) = error("Unused")

  override fun onServerChosen(url: ServerUrl): ServerChosenGraph = error("Unused")

  override fun onOfflineBudget(id: BudgetId, metadata: DbMetadata): BudgetGraph = error("Unused")

  override fun onBudgetClosed() = error("Unused")

  override fun close() = error("Unused")
}

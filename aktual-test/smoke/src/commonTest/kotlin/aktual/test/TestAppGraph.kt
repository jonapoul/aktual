package aktual.test

import aktual.budget.demo.DemoBudget
import aktual.budget.utils.BudgetFiles
import aktual.di.AppGraph
import aktual.di.RunLevelController
import aktual.di.RunLevelState

interface TestAppGraph : AppGraph {
  val runLevelController: RunLevelController
  val runLevelState: RunLevelState
  val demoBudget: DemoBudget
  val budgetFiles: BudgetFiles
}

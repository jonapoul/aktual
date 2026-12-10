package aktual.di

interface AppGraph : AktualGraph {
  val serverChosenGraphFactory: ServerChosenGraph.Factory
  val budgetGraphFactory: BudgetGraph.Factory

  override val coroutineScope: AppCoroutineScope
}

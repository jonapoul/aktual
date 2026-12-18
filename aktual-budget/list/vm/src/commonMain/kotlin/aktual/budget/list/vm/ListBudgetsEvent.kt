package aktual.budget.list.vm

import aktual.budget.model.BudgetId

sealed interface ListBudgetsEvent {
  data object NavToBudget : ListBudgetsEvent

  data object LogOut : ListBudgetsEvent

  data object SignOut : ListBudgetsEvent

  value class ShowSyncSheet(val id: BudgetId, val name: String) : ListBudgetsEvent
}

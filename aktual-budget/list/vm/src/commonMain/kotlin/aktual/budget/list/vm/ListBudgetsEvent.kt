package aktual.budget.list.vm

import aktual.budget.model.BudgetId

sealed interface ListBudgetsEvent {
  value object NavToBudget : ListBudgetsEvent

  value object LogOut : ListBudgetsEvent

  value object SignOut : ListBudgetsEvent

  value class ShowSyncSheet(val id: BudgetId, val name: String) : ListBudgetsEvent
}

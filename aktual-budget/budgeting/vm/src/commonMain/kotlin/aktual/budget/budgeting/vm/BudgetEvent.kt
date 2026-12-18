package aktual.budget.budgeting.vm

import aktual.budget.budgeting.domain.UndoToken

sealed interface BudgetEvent {
  // A change was written, which the token undoes
  data class Updated(val token: UndoToken) : BudgetEvent

  // How many categories were budgeted. The token is null if nothing changed
  data class TemplatesApplied(val count: Int, val token: UndoToken?) : BudgetEvent

  data object TemplatesPassed : BudgetEvent
}

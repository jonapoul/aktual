package aktual.budget.budgeting.vm

import aktual.budget.budgeting.domain.UndoToken

sealed interface BudgetEvent {
  // A change was written, which the token undoes
  value class Updated(val token: UndoToken) : BudgetEvent

  // How many categories were budgeted. The token is null if nothing changed
  value class TemplatesApplied(val count: Int, val token: UndoToken?) : BudgetEvent

  value object TemplatesPassed : BudgetEvent
}

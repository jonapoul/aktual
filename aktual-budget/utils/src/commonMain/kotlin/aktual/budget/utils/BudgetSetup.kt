package aktual.budget.utils

import aktual.budget.model.BudgetType
import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat

/** What a new budget starts with, in place of the defaults. */
data class BudgetSetup(
  val name: String,
  val budgetType: BudgetType = Envelope,
  val numberFormat: NumberFormat = Default,
  val hideFraction: Boolean = false,
  val dateFormat: DateFormat = Default,
  val firstDayOfWeek: FirstDayOfWeek = Default,
  val isLocalOnly: Boolean = false,
)

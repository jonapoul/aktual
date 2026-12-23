package aktual.budget.list.vm

import aktual.budget.model.BudgetType
import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat
import aktual.budget.utils.BudgetSetup
import androidx.compose.runtime.Immutable

/** Everything on the new budget screen but the name. */
@Immutable
data class NewBudgetForm(
  val budgetType: BudgetType = Envelope,
  val numberFormat: NumberFormat = Default,
  val hideFraction: Boolean = false,
  val dateFormat: DateFormat = Default,
  val firstDayOfWeek: FirstDayOfWeek = Default,
  val syncWithServer: Boolean = true,
) {
  internal constructor(
    formats: BudgetFormats,
  ) : this(
    numberFormat = formats.numberFormat,
    dateFormat = formats.dateFormat,
    firstDayOfWeek = formats.firstDayOfWeek,
  )

  internal fun toSetup(name: String) =
    BudgetSetup(
      name = name,
      budgetType = budgetType,
      numberFormat = numberFormat,
      hideFraction = hideFraction,
      dateFormat = dateFormat,
      firstDayOfWeek = firstDayOfWeek,
      isLocalOnly = !syncWithServer,
    )
}

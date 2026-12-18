package aktual.budget.reports.ui.report

import aktual.budget.reports.vm.FormulaEdits
import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface FormulaReportAction {
  value object Back : FormulaReportAction

  value object StartEditing : FormulaReportAction

  value object StopEditing : FormulaReportAction

  value object Save : FormulaReportAction

  value object Revert : FormulaReportAction

  @JvmInline value class Edit(val transform: (FormulaEdits) -> FormulaEdits) : FormulaReportAction

  value object EditName : FormulaReportAction

  value object EditFormula : FormulaReportAction

  value object EditColorRule : FormulaReportAction

  value object EditFontSize : FormulaReportAction

  value object AddQuery : FormulaReportAction

  @JvmInline value class EditQuery(val name: String) : FormulaReportAction
}

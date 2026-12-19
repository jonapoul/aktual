package aktual.budget.reports.ui.report

import androidx.compose.runtime.Immutable

// Shared by the reports that edit a draft of their settings, previewed by the chart until saved
@Immutable
internal sealed interface ReportEditorAction : CustomReportAction {
  value object Back : ReportEditorAction

  value object StartEditing : ReportEditorAction

  value object StopEditing : ReportEditorAction

  value object Revert : ReportEditorAction

  value object Save : ReportEditorAction
}

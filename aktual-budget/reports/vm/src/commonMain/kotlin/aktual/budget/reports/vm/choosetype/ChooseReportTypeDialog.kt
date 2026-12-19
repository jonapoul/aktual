package aktual.budget.reports.vm.choosetype

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ChooseReportTypeDialog {
  value object UnsupportedType : ChooseReportTypeDialog
}

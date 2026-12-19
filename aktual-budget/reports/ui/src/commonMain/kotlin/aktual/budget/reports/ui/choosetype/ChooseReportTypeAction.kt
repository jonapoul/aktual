package aktual.budget.reports.ui.choosetype

import aktual.budget.model.WidgetType
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface ChooseReportTypeAction

internal value object Back : ChooseReportTypeAction

@JvmInline internal value class Create(val type: WidgetType) : ChooseReportTypeAction

internal value object ShowDisabledDialog : ChooseReportTypeAction

internal value object DismissDialog : ChooseReportTypeAction

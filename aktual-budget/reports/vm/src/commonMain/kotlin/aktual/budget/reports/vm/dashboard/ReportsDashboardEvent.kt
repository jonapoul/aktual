package aktual.budget.reports.vm.dashboard

import aktual.budget.model.WidgetId
import androidx.compose.runtime.Immutable

@Immutable
sealed interface ReportsDashboardEvent {
  // Taken off the dashboard, which can be undone
  @JvmInline value class Removed(val id: WidgetId) : ReportsDashboardEvent

  value object RemoveFailed : ReportsDashboardEvent

  value object RestoreFailed : ReportsDashboardEvent
}

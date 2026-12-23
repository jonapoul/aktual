package aktual.budget.reports.vm.dashboard

import aktual.budget.model.WidgetId
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable
sealed interface ReportsDashboardEvent {
  // Taken off the dashboard, which can be undone
  @JvmInline value class Removed(val id: WidgetId) : ReportsDashboardEvent

  data object RemoveFailed : ReportsDashboardEvent

  data object RestoreFailed : ReportsDashboardEvent
}

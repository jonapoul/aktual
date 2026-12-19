package aktual.budget.reports.ui.dashboard

import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.dashboard.ReportsDashboardEvent
import aktual.core.l10n.Res
import aktual.core.l10n.common_undo
import aktual.core.l10n.reports_dashboard_remove_failed
import aktual.core.l10n.reports_dashboard_removed
import aktual.core.l10n.reports_dashboard_restore_failed
import aktual.core.ui.showErrorSnackbar
import aktual.core.ui.showNoticeSnackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import org.jetbrains.compose.resources.getString

internal suspend fun SnackbarHostState.showEvent(
  event: ReportsDashboardEvent,
  onUndo: (WidgetId) -> Unit,
) {
  when (event) {
    is Removed -> showRemoved(event, onUndo)
    RemoveFailed -> showErrorSnackbar(getString(Res.string.reports_dashboard_remove_failed))
    RestoreFailed -> showErrorSnackbar(getString(Res.string.reports_dashboard_restore_failed))
  }
}

private suspend fun SnackbarHostState.showRemoved(
  event: ReportsDashboardEvent.Removed,
  onUndo: (WidgetId) -> Unit,
) {
  val result =
    showNoticeSnackbar(
      message = getString(Res.string.reports_dashboard_removed),
      actionLabel = getString(Res.string.common_undo),
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed) {
    onUndo(event.id)
  }
}

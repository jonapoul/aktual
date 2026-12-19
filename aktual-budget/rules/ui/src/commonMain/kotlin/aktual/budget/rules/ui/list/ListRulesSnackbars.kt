package aktual.budget.rules.ui.list

import aktual.budget.model.RuleId
import aktual.budget.rules.vm.list.ListRulesEvent
import aktual.core.l10n.Res
import aktual.core.l10n.common_undo
import aktual.core.l10n.rules_delete_failed
import aktual.core.l10n.rules_delete_linked_to_schedule
import aktual.core.l10n.rules_deleted
import aktual.core.l10n.rules_restore_failed
import aktual.core.ui.showErrorSnackbar
import aktual.core.ui.showNoticeSnackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import org.jetbrains.compose.resources.getString

internal suspend fun SnackbarHostState.showEvent(event: ListRulesEvent, onUndo: (RuleId) -> Unit) {
  when (event) {
    is Deleted -> showDeleted(event, onUndo)
    DeleteFailed -> showErrorSnackbar(getString(Res.string.rules_delete_failed))
    LinkedToSchedule -> showErrorSnackbar(getString(Res.string.rules_delete_linked_to_schedule))
    RestoreFailed -> showErrorSnackbar(getString(Res.string.rules_restore_failed))
  }
}

private suspend fun SnackbarHostState.showDeleted(
  event: ListRulesEvent.Deleted,
  onUndo: (RuleId) -> Unit,
) {
  val result =
    showNoticeSnackbar(
      message = getString(Res.string.rules_deleted),
      actionLabel = getString(Res.string.common_undo),
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed) {
    onUndo(event.id)
  }
}

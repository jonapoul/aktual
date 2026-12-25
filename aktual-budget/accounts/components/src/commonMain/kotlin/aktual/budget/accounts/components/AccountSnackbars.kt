package aktual.budget.accounts.components

import aktual.budget.accounts.domain.AccountUndo
import aktual.budget.accounts.vm.close.CloseAccountEvent
import aktual.budget.accounts.vm.edit.EditAccountEvent
import aktual.core.l10n.Res
import aktual.core.l10n.accounts_close_closed
import aktual.core.l10n.accounts_close_unlink_failed
import aktual.core.l10n.accounts_delete_unlink_failed
import aktual.core.l10n.accounts_edit_renamed
import aktual.core.l10n.accounts_edit_saved
import aktual.core.l10n.accounts_manage_reopened
import aktual.core.l10n.common_deleted_suffix
import aktual.core.l10n.common_undo
import aktual.core.ui.showNoticeSnackbar
import aktual.core.ui.showWarningSnackbar
import androidx.compose.material3.SnackbarDuration.Long
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarResult.ActionPerformed
import org.jetbrains.compose.resources.getString

suspend fun SnackbarHostState.showUndoable(message: String): SnackbarResult =
  showNoticeSnackbar(
    message = message,
    actionLabel = getString(Res.string.common_undo),
    duration = Long,
  )

internal suspend fun SnackbarHostState.showSaved(
  event: EditAccountEvent.Saved,
  undo: (AccountUndo) -> Unit,
) {
  val resource =
    if (event.renamedFrom == null) {
      Res.string.accounts_edit_saved
    } else {
      Res.string.accounts_edit_renamed
    }
  if (showUndoable(getString(resource, event.name)) == ActionPerformed) undo(event.undo)
}

suspend fun SnackbarHostState.showReopened(
  name: String,
  reopened: AccountUndo,
  undo: (AccountUndo) -> Unit,
) {
  val message = getString(Res.string.accounts_manage_reopened, name)
  if (showUndoable(message) == ActionPerformed) undo(reopened)
}

suspend fun SnackbarHostState.showClosed(
  event: CloseAccountEvent.Closed,
  undo: (AccountUndo) -> Unit,
) {
  val result =
    if (event.unlinkFailed) {
      showWarningSnackbar(
        message = getString(Res.string.accounts_close_unlink_failed, event.name),
        actionLabel = getString(Res.string.common_undo),
        duration = Long,
      )
    } else {
      val resource =
        if (event.deleted) Res.string.common_deleted_suffix else Res.string.accounts_close_closed
      showUndoable(getString(resource, event.name))
    }
  if (result == ActionPerformed) undo(event.undo)
}

suspend fun SnackbarHostState.showDeleted(event: CloseAccountEvent.Deleted) {
  if (event.unlinkFailed) {
    val message = getString(Res.string.accounts_delete_unlink_failed, event.name)
    showWarningSnackbar(message, duration = Long)
  } else {
    showNoticeSnackbar(getString(Res.string.common_deleted_suffix, event.name))
  }
}

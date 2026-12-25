package aktual.budget.accounts.ui.manage

import aktual.budget.accounts.components.showReopened
import aktual.budget.accounts.components.showUndoable
import aktual.budget.accounts.domain.AccountUndo
import aktual.budget.accounts.vm.manage.ManageAccountsEvent
import aktual.core.l10n.Res
import aktual.core.l10n.accounts_manage_group_moved
import aktual.core.l10n.accounts_manage_group_name_taken
import aktual.core.l10n.accounts_manage_group_renamed
import aktual.core.l10n.accounts_manage_moved
import aktual.core.l10n.accounts_manage_ungrouped
import aktual.core.l10n.common_deleted_suffix
import aktual.core.l10n.common_save_change_failed
import aktual.core.ui.showErrorSnackbar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult.ActionPerformed
import org.jetbrains.compose.resources.getString

internal suspend fun SnackbarHostState.showEvent(
  event: ManageAccountsEvent,
  undo: (AccountUndo) -> Unit,
) =
  when (event) {
    is AccountMoved -> showAccountMoved(event, undo)
    is GroupMoved -> showGroupMoved(event, undo)
    is Reopened -> showReopened(event.name, event.undo, undo)
    is GroupRenamed -> showGroupRenamed(event, undo)
    is GroupDeleted -> showGroupDeleted(event, undo)
    is GroupNameTaken -> showGroupNameTaken(event)
    is ActionFailed -> showActionFailed()
  }

private suspend fun SnackbarHostState.showAccountMoved(
  event: ManageAccountsEvent.AccountMoved,
  undo: (AccountUndo) -> Unit,
) {
  val group = event.group ?: getString(Res.string.accounts_manage_ungrouped)
  val message = getString(Res.string.accounts_manage_moved, event.name, group)
  if (showUndoable(message) == ActionPerformed) undo(event.undo)
}

private suspend fun SnackbarHostState.showGroupMoved(
  event: ManageAccountsEvent.GroupMoved,
  undo: (AccountUndo) -> Unit,
) {
  val message = getString(Res.string.accounts_manage_group_moved, event.name)
  if (showUndoable(message) == ActionPerformed) undo(event.undo)
}

private suspend fun SnackbarHostState.showGroupRenamed(
  event: ManageAccountsEvent.GroupRenamed,
  undo: (AccountUndo) -> Unit,
) {
  val message = getString(Res.string.accounts_manage_group_renamed, event.from, event.to)
  if (showUndoable(message) == ActionPerformed) undo(event.undo)
}

private suspend fun SnackbarHostState.showGroupDeleted(
  event: ManageAccountsEvent.GroupDeleted,
  undo: (AccountUndo) -> Unit,
) {
  val message = getString(Res.string.common_deleted_suffix, event.name)
  if (showUndoable(message) == ActionPerformed) undo(event.undo)
}

private suspend fun SnackbarHostState.showGroupNameTaken(
  event: ManageAccountsEvent.GroupNameTaken,
) {
  showErrorSnackbar(getString(Res.string.accounts_manage_group_name_taken, event.name))
}

private suspend fun SnackbarHostState.showActionFailed() {
  showErrorSnackbar(getString(Res.string.common_save_change_failed))
}

package aktual.budget.tags.ui.list

import aktual.budget.tags.vm.list.ListTagsEvent
import aktual.budget.tags.vm.list.TagItem
import aktual.core.l10n.Res
import aktual.core.l10n.common_undo
import aktual.core.l10n.tags_delete_failed
import aktual.core.l10n.tags_delete_failed_unknown
import aktual.core.l10n.tags_deleted
import aktual.core.l10n.tags_hidden
import aktual.core.l10n.tags_restore_failed
import aktual.core.l10n.tags_visibility_failed
import aktual.core.ui.showErrorSnackbar
import aktual.core.ui.showNoticeSnackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import org.jetbrains.compose.resources.getString

internal suspend fun SnackbarHostState.showDeleted(
  event: ListTagsEvent.Deleted,
  onUndo: (TagItem) -> Unit,
) {
  val result =
    showNoticeSnackbar(
      message = getString(Res.string.tags_deleted, event.item.tag),
      actionLabel = getString(Res.string.common_undo),
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed) {
    onUndo(event.item)
  }
}

internal suspend fun SnackbarHostState.showDeleteFailed(event: ListTagsEvent.DeleteFailed) {
  showErrorSnackbar(
    event.tag?.let { getString(Res.string.tags_delete_failed, it) }
      ?: getString(Res.string.tags_delete_failed_unknown),
  )
}

internal suspend fun SnackbarHostState.showRestoreFailed(event: ListTagsEvent.RestoreFailed) {
  showErrorSnackbar(getString(Res.string.tags_restore_failed, event.tag))
}

internal suspend fun SnackbarHostState.showTagHidden(
  event: ListTagsEvent.Hidden,
  onUndo: (TagItem) -> Unit,
) {
  val result =
    showNoticeSnackbar(
      message = getString(Res.string.tags_hidden, event.item.tag),
      actionLabel = getString(Res.string.common_undo),
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed) {
    onUndo(event.item)
  }
}

internal suspend fun SnackbarHostState.showVisibilityFailed(event: ListTagsEvent.VisibilityFailed) {
  showErrorSnackbar(getString(Res.string.tags_visibility_failed, event.tag))
}

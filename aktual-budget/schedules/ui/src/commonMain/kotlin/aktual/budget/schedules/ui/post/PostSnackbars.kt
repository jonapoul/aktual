package aktual.budget.schedules.ui.post

import aktual.budget.schedules.domain.PostedSchedule
import aktual.core.l10n.Res
import aktual.core.l10n.common_undo
import aktual.core.l10n.common_unnamed_schedule
import aktual.core.l10n.list_schedules_post_failed
import aktual.core.l10n.list_schedules_posted
import aktual.core.l10n.list_schedules_unpost_failed
import aktual.core.ui.showErrorSnackbar
import aktual.core.ui.showNoticeSnackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import org.jetbrains.compose.resources.getString

// Each takes the schedule's name, or null if it has none
internal suspend fun SnackbarHostState.showPosted(
  name: String?,
  posted: PostedSchedule,
  onUndo: () -> Unit,
) {
  val result =
    showNoticeSnackbar(
      message = getString(Res.string.list_schedules_posted, label(name)),
      actionLabel = getString(Res.string.common_undo).takeIf { posted.canUndo },
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed) {
    onUndo()
  }
}

internal suspend fun SnackbarHostState.showPostFailed(name: String?) {
  showErrorSnackbar(getString(Res.string.list_schedules_post_failed, label(name)))
}

internal suspend fun SnackbarHostState.showUnpostFailed(name: String?) {
  showErrorSnackbar(getString(Res.string.list_schedules_unpost_failed, label(name)))
}

private suspend fun label(name: String?): String =
  name ?: getString(Res.string.common_unnamed_schedule)

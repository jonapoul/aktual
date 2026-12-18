package aktual.budget.schedules.ui.list

import aktual.budget.schedules.domain.Schedule
import aktual.core.icons.AktualIcons
import aktual.core.icons.Check
import aktual.core.icons.Refresh
import aktual.core.icons.Trash
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.PostAdd
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowShape
import aktual.core.ui.contrastingTextColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun SwipeableListSchedulesItem(
  schedule: Schedule,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<ListSchedulesAction>,
  modifier: Modifier = Modifier,
  query: String = "",
) {
  RowActionsBox(
    name = schedule.name,
    actions = swipeActions(schedule, onOpenChange, onAction),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) { menuButton ->
    ListSchedulesItem(
      schedule = schedule,
      menuButton = menuButton,
      query = query,
      onClick = { onAction(Open(schedule.id)) },
    )
  }
}

@Composable
private fun swipeActions(
  schedule: Schedule,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<ListSchedulesAction>,
): ImmutableList<RowAction> {
  fun action(action: ListSchedulesAction): () -> Unit = {
    onOpenChange(false)
    onAction(action)
  }

  val deleteBackground = colors.errorText
  val delete =
    RowAction(
      text = Strings.commonDelete,
      icon = AktualIcons.Trash,
      background = deleteBackground,
      foreground = deleteBackground.contrastingTextColor(),
      isDestructive = true,
      onClick = action(Delete(schedule)),
    )

  if (schedule.isCompleted) {
    val restartBackground = colors.accent
    return persistentListOf(
      RowAction(
        text = Strings.listSchedulesRestart,
        icon = AktualIcons.Refresh,
        background = restartBackground,
        foreground = restartBackground.contrastingTextColor(),
        onClick = action(Restart(schedule)),
      ),
      delete,
    )
  }

  val completeBackground = colors.noticeBackground
  return persistentListOf(
    RowAction(
      text = Strings.listSchedulesPost,
      icon = MaterialIcons.PostAdd,
      background = colors.tableRowHeaderBackground,
      foreground = colors.tableRowHeaderText,
      onClick = action(Post(schedule)),
    ),
    RowAction(
      text = Strings.listSchedulesComplete,
      icon = AktualIcons.Check,
      background = completeBackground,
      foreground = completeBackground.contrastingTextColor(),
      onClick = action(Complete(schedule)),
    ),
    delete,
  )
}

@Preview
@Composable
private fun PreviewSwipeableListSchedulesItem(
  @PreviewParameter(SwipeableProvider::class) params: ColorParams<Schedule>,
) =
  PreviewWithColorParams(params) {
    SwipeableListSchedulesItem(schedule = this, isOpen = true, onOpenChange = {}, onAction = {})
  }

private class SwipeableProvider :
  ColorParamsProvider<Schedule>(
    "Upcoming" to ListSchedulesPreview.scheduleA,
    "Completed" to ListSchedulesPreview.scheduleCompleted,
  )

package aktual.budget.schedules.ui.post

import aktual.budget.transactions.domain.MIN_TRANSACTION_DATE
import aktual.core.l10n.Strings
import aktual.core.ui.AktualDatePickerDialog
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DatesFrom
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.formatted
import aktual.core.ui.rememberLocalDatePickerState
import aktual.core.ui.selectedLocalDate
import aktual.theme.Colors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.datetime.LocalDate

// Posts a transaction for the occurrence on [nextDate], on a date the user chooses
@Composable
internal fun PostScheduleSheet(
  nextDate: LocalDate,
  today: LocalDate,
  onPost: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
) {
  var isPickingDate by remember { mutableStateOf(false) }
  val post = { date: LocalDate ->
    onDismiss()
    onPost(date)
  }

  AktualModalBottomSheet(onDismissRequest = onDismiss) {
    PostScheduleSheetContent(
      nextDate = nextDate,
      today = today,
      onPost = post,
      onPickDate = { isPickingDate = true },
    )
  }

  if (isPickingDate) {
    PostDateDialog(today = today, onPost = post, onDismiss = { isPickingDate = false })
  }
}

@Composable
internal fun PostScheduleSheetContent(
  nextDate: LocalDate,
  today: LocalDate,
  onPost: (LocalDate) -> Unit,
  onPickDate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth().padding(bottom = Dimens.VeryHuge)) {
    Column(
      modifier = Modifier.padding(horizontal = Dimens.Huge, vertical = Dimens.Large),
      verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
    ) {
      Text(
        modifier = Modifier.semantics { heading() },
        text = Strings.listSchedulesPostTitle,
        style = typography.headlineSmall,
      )
      Text(
        text = Strings.listSchedulesPostCovers(nextDate.formatted()),
        style = typography.bodyMedium,
        color = colors.textTertiary,
      )
    }
    PostOption(
      title = Strings.listSchedulesPostToday,
      description = today.formatted(),
      onClick = { onPost(today) },
    )
    if (nextDate != today) {
      PostOption(
        title = Strings.listSchedulesPostScheduled,
        description = nextDate.formatted(),
        onClick = { onPost(nextDate) },
      )
    }
    PostOption(
      title = Strings.listSchedulesPostPick,
      description = Strings.listSchedulesPostPickHint,
      onClick = onPickDate,
    )
  }
}

@Composable
private fun PostOption(title: String, description: String, onClick: () -> Unit) {
  ListItem(
    modifier = Modifier.clickable(onClick = onClick),
    content = { Text(title) },
    supportingContent = { Text(description) },
    colors = colors.option(),
  )
}

@Composable
internal fun PostDateDialog(
  today: LocalDate,
  onPost: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
) {
  val state =
    rememberLocalDatePickerState(
      initialDate = today,
      yearRange = MIN_TRANSACTION_DATE.year..DatePickerDefaults.YearRange.last,
      selectableDates = PostDates,
    )
  AktualDatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      DialogTextButton(
        kind = Primary,
        text = Strings.listSchedulesPost,
        isEnabled = state.selectedDateMillis != null,
        onClick = { state.selectedLocalDate?.let(onPost) },
      )
    },
    dismissButton = { DialogTextButton(text = Strings.commonCancel, onClick = onDismiss) },
    content = { DatePicker(state = state) },
  )
}

@Composable
private fun Colors.option(): ListItemColors =
  ListItemDefaults.colors(
    containerColor = Transparent,
    headlineColor = pageText,
    supportingColor = pageTextSubdued,
  )

// Saving a transaction rejects earlier dates
private val PostDates = DatesFrom(MIN_TRANSACTION_DATE)

private val PreviewToday = LocalDate(2026, 12, 24)
private val PreviewNextDate = LocalDate(2026, 12, 28)

@Preview
@Composable
private fun PreviewPostScheduleSheet(
  @PreviewParameter(PostScheduleSheetProvider::class) params: ColorParams<LocalDate>,
) =
  PreviewWithColorParams(params, isModal = true) {
    PostScheduleSheetContent(
      nextDate = PreviewNextDate,
      today = this,
      onPost = {},
      onPickDate = {},
    )
  }

private class PostScheduleSheetProvider :
  ColorParamsProvider<LocalDate>(PreviewToday, PreviewNextDate)

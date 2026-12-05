package aktual.app.nav

import aktual.budget.model.SyncFailure
import aktual.budget.model.SyncHistory
import aktual.budget.model.SyncState
import aktual.budget.model.SyncState.SyncFailed
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.formatted
import aktual.core.ui.highlighted
import aktual.core.ui.padding
import aktual.core.ui.tabular
import aktual.theme.Colors
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SyncStatusSheet(
  status: StateFlow<SyncStatus>,
  onSync: () -> Unit,
  onDismiss: () -> Unit,
) {
  val state by status.collectAsState()
  AktualModalBottomSheet(onDismissRequest = onDismiss) {
    SyncStatusSheetContent(status = state, onSync = onSync)
  }
}

@Composable
private fun SyncStatusSheetContent(
  status: SyncStatus,
  onSync: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = Dimens.Huge).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    Text(
      modifier = Modifier.semantics { heading() },
      text = Strings.syncSheetTitle,
      style = typography.headlineSmall,
    )

    CurrentState(status.state, status.history.lastSuccess)

    status.history.lastFailure?.let { LastFailure(it) }

    AktualButton(
      modifier = Modifier.fillMaxWidth(),
      text = Strings.syncSheetSyncNow,
      kind = Primary,
      isLoading = status.state is Syncing,
      onClick = onSync,
    )
  }
}

@Composable
private fun CurrentState(state: SyncState, lastSuccess: Instant?) {
  SheetCard {
    val text = if (state is Inactive) Strings.syncSheetIdle else state.text()
    val tint = state.sheetTint(colors)
    val transition = rememberInfiniteTransition(label = "sync")
    val rotation by transition.animateFloat(0f, -360f, SyncAnimationSpec, "sync-rotation")

    Row(
      horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
      verticalAlignment = CenterVertically,
    ) {
      Image(
        modifier = Modifier.size(20.dp).rotate(if (state is Syncing) rotation else 0f),
        imageVector = state.icon(),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
      )
      Text(text = text, style = typography.bodyLarge, color = tint)
    }

    Text(
      text =
        if (lastSuccess == null) {
          Strings.syncSheetNeverSynced
        } else {
          Strings.syncSheetLastSuccess(lastSuccess.formattedTime())
        },
      style = typography.bodyMedium.tabular(),
      color = colors.pageTextSubdued,
    )
  }
}

@Composable
private fun LastFailure(failure: SyncFailure) {
  SheetCard {
    Text(
      text = Strings.syncSheetLastFailure(failure.time.formattedTime()),
      style = typography.bodyLarge.tabular(),
      color = colors.errorText,
    )

    Text(text = failure.reason.description(), style = typography.bodyMedium)

    val reason = failure.reason
    if (reason is SyncFailed) {
      SelectionContainer {
        Text(
          text = reason.cause,
          style = typography.bodySmall,
          color = colors.pageTextSubdued,
        )
      }
    }
  }
}

// Cards share modalBackground in most themes, so they'd vanish on the sheet
@Composable
private fun SheetCard(content: @Composable ColumnScope.() -> Unit) =
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(CardShape)
        .background(colors.highlighted(colors.modalBackground), CardShape)
        .padding(Dimens.VeryLarge.padding),
    verticalArrangement = Arrangement.spacedBy(Dimens.Large),
    content = content,
  )

@Composable
private fun SyncState.Failure.description(): String =
  when (this) {
    NoToken -> Strings.syncSheetNoToken
    ClockDrift -> Strings.syncSheetClockDrift
    FileNotFound -> Strings.syncSheetFileNotFound
    is SyncFailed -> Strings.syncSheetFailed
  }

@Stable
private fun SyncState.sheetTint(colors: Colors) =
  when (this) {
    NoToken -> colors.warningText
    ClockDrift -> colors.errorText
    FileNotFound -> colors.errorText
    is SyncFailed -> colors.errorText
    Syncing -> colors.reportsBlue
    Inactive -> colors.pageText
  }

// Just the time for today, so the date only shows when the app has been open for days
@Composable
@ReadOnlyComposable
private fun Instant.formattedTime(): String {
  val zone = TimeZone.currentSystemDefault()
  val dateTime = toLocalDateTime(zone)
  val time = dateTime.time.format(TimeFormat)
  return if (dateTime.date == Clock.System.todayIn(zone)) {
    time
  } else {
    "${dateTime.date.formatted()} $time"
  }
}

private val TimeFormat = LocalTime.Format {
  hour()
  char(':')
  minute()
  char(':')
  second()
}

@Preview
@Composable
private fun PreviewSyncStatusSheet(
  @PreviewParameter(SyncStatusProvider::class) params: ColorParams<SyncStatus>,
) =
  PreviewWithColorParams(params, isModal = true) {
    SyncStatusSheetContent(status = this, onSync = {})
  }

private class SyncStatusProvider :
  ColorParamsProvider<SyncStatus>(
    SyncStatus(Inactive, SyncHistory()),
    SyncStatus(Inactive, SyncHistory(lastSuccess = SUCCESS)),
    SyncStatus(Syncing, SyncHistory(lastSuccess = SUCCESS)),
    SyncStatus(
      Inactive,
      SyncHistory(
        lastSuccess = SUCCESS,
        lastFailure = SyncFailure(SyncFailed("NetworkError(cause=timeout)"), FAILURE),
      ),
    ),
    SyncStatus(
      ClockDrift,
      SyncHistory(lastFailure = SyncFailure(ClockDrift, FAILURE)),
    ),
  ) {
  private companion object {
    val SUCCESS = Instant.fromEpochSeconds(1_764_900_000)
    private val FAILURE = Instant.fromEpochSeconds(1_764_900_300)
  }
}

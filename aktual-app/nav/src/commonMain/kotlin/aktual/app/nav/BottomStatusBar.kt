package aktual.app.nav

import aktual.budget.model.SyncState
import aktual.budget.model.SyncState.SyncFailed
import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowsSynchronize
import aktual.core.icons.CloudCheck
import aktual.core.icons.CloudUnknown
import aktual.core.icons.CloudWarning
import aktual.core.icons.ExclamationOutline
import aktual.core.l10n.Strings
import aktual.core.model.PingState
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.BottomBarState.Visible
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.theme.BottomBarThemeAttrs
import aktual.theme.Colors
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterEnd
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val FONT_SIZE = textSizes.tiny
private val ICON_SIZE = 12.dp
private val PADDING = PaddingValues(vertical = Dimens.Medium, horizontal = Dimens.Large)

@Composable
fun BottomStatusBar(
  state: Visible,
  attrs: BottomBarThemeAttrs,
  onClickSyncState: () -> Unit,
  onMeasureHeight: (Dp) -> Unit,
  modifier: Modifier = Modifier,
  density: Density = LocalDensity.current,
) {
  val onPositioned = { c: LayoutCoordinates ->
    with(density) { onMeasureHeight(c.size.height.toDp()) }
  }

  Row(
    modifier = modifier.onGloballyPositioned(onPositioned).padding(PADDING).fillMaxWidth(),
    verticalAlignment = CenterVertically,
  ) {
    state.budgetName?.let { name ->
      Text(
        modifier = Modifier.weight(1f),
        text = loadedString(name),
        fontSize = FONT_SIZE,
        color = attrs.foreground(colors),
        maxLines = 1,
        overflow = Ellipsis,
      )

      state.syncState?.let { SyncState(it, attrs, onClickSyncState) }
    }

    Box(modifier = Modifier.weight(1f), contentAlignment = CenterEnd) {
      PingState(state.pingState)
    }
  }
}

@Composable
private fun PingState(
  state: PingState,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
    verticalAlignment = CenterVertically,
  ) {
    val text = state.text()
    val tint = state.tint(colors)
    Image(
      modifier = Modifier.size(ICON_SIZE),
      imageVector = state.icon(),
      contentDescription = text,
      colorFilter = ColorFilter.tint(tint),
    )

    Text(text = text, fontSize = FONT_SIZE, color = tint, maxLines = 1, overflow = Ellipsis)
  }
}

@Stable
private fun PingState.icon() =
  when (this) {
    Success -> AktualIcons.CloudCheck
    Failure -> AktualIcons.CloudWarning
    Unknown -> AktualIcons.CloudUnknown
  }

@Composable
private fun PingState.text() =
  when (this) {
    Success -> Strings.connectionConnected
    Failure -> Strings.connectionDisconnected
    Unknown -> Strings.commonUnknown
  }

@Stable
private fun PingState.tint(colors: Colors) =
  when (this) {
    Success -> colors.noticeText
    Failure -> colors.warningText
    Unknown -> colors.textTertiary
  }

@Composable
private fun loadedString(budgetName: String): AnnotatedString {
  val budgetLoaded = Strings.budgetLoaded
  return remember(budgetName, budgetLoaded) {
    buildAnnotatedString {
      append(budgetLoaded)
      append("  ")
      withStyle(SpanStyle(fontWeight = Bold)) { append(budgetName) }
    }
  }
}

private val SyncAnimationSpec =
  infiniteRepeatable<Float>(
    animation = tween(durationMillis = 1000, easing = LinearEasing),
    repeatMode = Restart,
  )

// Only animates while syncing, so an idle status bar doesn't keep drawing frames
@Composable
internal fun Modifier.spinWhileSyncing(state: SyncState): Modifier {
  if (state !is Syncing) return this
  val transition = rememberInfiniteTransition(label = "sync")
  val rotation by transition.animateFloat(0f, -360f, SyncAnimationSpec, "sync-rotation")
  return graphicsLayer { rotationZ = rotation }
}

@Composable
private fun SyncState(
  state: SyncState,
  attrs: BottomBarThemeAttrs,
  onClickSyncState: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val text = state.text()
  val tint = state.tint(colors, attrs)

  Row(
    modifier =
      modifier
        .padding(horizontal = Dimens.Medium)
        .clickable(onClickLabel = Strings.syncSheetTitle, onClick = onClickSyncState),
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
    verticalAlignment = CenterVertically,
  ) {
    Image(
      modifier = Modifier.size(ICON_SIZE).spinWhileSyncing(state),
      imageVector = state.icon(),
      contentDescription = text,
      colorFilter = ColorFilter.tint(tint),
    )

    Text(text = text, fontSize = FONT_SIZE, color = tint, maxLines = 1, overflow = Ellipsis)
  }
}

@Stable
internal fun SyncState.icon() =
  when (this) {
    NoToken -> AktualIcons.ExclamationOutline
    ClockDrift -> AktualIcons.ExclamationOutline
    FileNotFound -> AktualIcons.ExclamationOutline
    is SyncFailed -> AktualIcons.ExclamationOutline
    Syncing -> AktualIcons.ArrowsSynchronize
    Inactive -> AktualIcons.ArrowsSynchronize
  }

@Composable
internal fun SyncState.text() =
  when (this) {
    NoToken -> Strings.syncNoToken
    ClockDrift -> Strings.syncClockDrift
    FileNotFound -> Strings.syncFileNotFound
    is SyncFailed -> Strings.syncFailed
    Syncing -> Strings.commonSyncing
    Inactive -> Strings.sync
  }

@Stable
private fun SyncState.tint(colors: Colors, attrs: BottomBarThemeAttrs) =
  when (this) {
    NoToken -> colors.warningText
    ClockDrift -> colors.errorText
    FileNotFound -> colors.errorText
    is SyncFailed -> colors.errorText
    Syncing,
    Inactive -> attrs.foreground(colors)
  }

@Preview
@Composable
private fun PreviewBottomBar(
  @PreviewParameter(BottomBarProvider::class) params: ColorParams<BottomBarParams>,
) =
  PreviewWithColorParams(params) {
    BottomStatusBar(
      modifier = Modifier.fillMaxWidth(),
      state = Visible(state, syncState, budgetName),
      onMeasureHeight = {},
      onClickSyncState = {},
      attrs =
        BottomBarThemeAttrs(
          shouldHazeOnRootLevel = true,
          background = { cardBackground },
          foreground = { pageText },
        ),
    )
  }

private data class BottomBarParams(
  val state: PingState,
  val syncState: SyncState = Inactive,
  val budgetName: String? = null,
)

private class BottomBarProvider :
  ColorParamsProvider<BottomBarParams>(
    BottomBarParams(state = Success, budgetName = NAME),
    BottomBarParams(state = Success, syncState = NoToken, budgetName = NAME),
    BottomBarParams(state = Success, syncState = SyncFailed("abc"), budgetName = NAME),
    BottomBarParams(state = Success, syncState = ClockDrift, budgetName = NAME),
    BottomBarParams(state = Success, syncState = FileNotFound, budgetName = NAME),
    BottomBarParams(state = Success, syncState = Syncing, budgetName = NAME),
    BottomBarParams(state = Success, syncState = ClockDrift, budgetName = LONG_NAME),
    BottomBarParams(state = Failure),
    BottomBarParams(state = Unknown),
  ) {
  private companion object {
    const val NAME = "My Budget"
    const val LONG_NAME = "Household budget for the whole family, shared with everyone"
  }
}

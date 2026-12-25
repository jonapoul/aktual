package aktual.core.ui

import aktual.budget.model.BarEffect
import aktual.budget.model.BarGlassStyle
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.CollapsingTopBarBehavior.Content
import aktual.theme.BottomBarThemeAttrs
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun Modifier.hazedBottomBar(
  attrs: BottomBarThemeAttrs = LocalBottomBarThemeAttrs.current.current,
  state: HazeState = LocalHazeState.current,
  config: HazeConfig = LocalHazeConfig.current,
): Modifier {
  val color = attrs.background(colors)
  val input = HazeInput.Sources(state)
  return when (config.appBarEffect) {
    // when the effect is off, fall back to a flat fill with the same color, so the bar still
    // matches what the blurred/glass variant would have shown
    None -> background(color)
    Blur ->
      hazeBlur(input = input, style = blurStyle(color, config.barBlurRadius, config.barBlurAlpha))
    ProgressiveBlur ->
      hazeBlur(input = input, style = progressiveBlurStyle(BottomBarProgressive))
        .progressiveTint(color, config.barBlurAlpha, fadeDown = false)
    Glass -> hazeGlass(input = input, style = barGlassStyle(color, config, Bottom))
  }
}

/**
 * Creates a [HazedTopBarState] for use with a transparent TopAppBar that applies the configured
 * [BarEffect]. When the effect is enabled, the content scrolls behind the TopAppBar with a
 * blur/glass effect. When disabled, normal Scaffold padding behavior is used.
 */
@Composable
fun rememberHazedTopBarState(): HazedTopBarState {
  val hazeState = rememberHazeState()
  val effect = LocalHazeConfig.current.appBarEffect
  val scrollBehavior = rememberCollapsingTopBarBehavior()
  return remember(hazeState, effect, scrollBehavior) {
    HazedTopBarState(hazeState, effect, scrollBehavior)
  }
}

@Stable
data class HazedTopBarState(
  val hazeState: HazeState,
  val effect: BarEffect,
  val scrollBehavior: CollapsingTopBarBehavior? = null,
) {
  val enabled: Boolean
    get() = effect != None
}

/**
 * Variant that scales the effect with the scroll position. Intensity ramps from fully transparent
 * to fully applied as [scrollOffset] (in pixels) grows from zero to the top bar's own measured
 * height, which is captured from the bar's layout pass.
 *
 * In short windows the bar also hides while [scrollable] scrolls down, if it's passed the state's
 * [HazedTopBarState.scrollBehavior]. It stays on screen while [scrollable] returns null.
 * [movesWithBar] is whether resizing the bar moves the content, which isn't the case for reversed
 * lists or once the space for the bar has scrolled out of view.
 */
@Composable
fun Modifier.hazedTopBar(
  state: HazedTopBarState,
  scrollOffset: () -> Float,
  config: HazeConfig = LocalHazeConfig.current,
  movesWithBar: () -> Boolean = { true },
  scrollable: () -> ScrollableState? = { null },
): Modifier {
  state.scrollBehavior?.let { behavior ->
    CollapsingTopBarEffect(behavior, Content(scrollable, scrollOffset, movesWithBar))
  }

  if (!state.enabled) return this

  var barHeightPx by remember { mutableIntStateOf(0) }
  val measured = onSizeChanged { barHeightPx = it.height }
  val currentScrollOffset by rememberUpdatedState(scrollOffset)

  val progress = remember {
    derivedStateOf {
      val height = barHeightPx
      if (height <= 0) 0f else (currentScrollOffset() / height).coerceIn(0f, 1f)
    }
  }
  val visible by remember { derivedStateOf { progress.value > 0f } }

  if (!visible) return measured

  val color = colors.cardBackground
  val input = HazeInput.Sources(state.hazeState)
  return when (state.effect) {
    None -> measured
    Blur ->
      measured.hazeBlur(
        input = input,
        style = blurStyle(color, config.barBlurRadius, config.barBlurAlpha) { progress.value },
      )
    ProgressiveBlur ->
      measured
        .hazeBlur(input = input, style = progressiveBlurStyle(TopBarProgressive) { progress.value })
        .progressiveTint(color, config.barBlurAlpha, fadeDown = true) { progress.value }
    Glass ->
      measured.hazeGlass(
        input = input,
        style = barGlassStyle(color, config, Top) { progress.value },
      )
  }
}

@Composable
fun Modifier.hazedTopBar(
  state: HazedTopBarState,
  listState: LazyListState,
  config: HazeConfig = LocalHazeConfig.current,
): Modifier =
  hazedTopBar(
    state = state,
    scrollOffset = { listState.topBarHazeOffset() },
    config = config,
    scrollable = { listState },
  )

@Composable
fun Modifier.hazedTopBar(
  state: HazedTopBarState,
  scrollState: ScrollState,
  config: HazeConfig = LocalHazeConfig.current,
): Modifier =
  hazedTopBar(
    state = state,
    scrollOffset = { scrollState.value.toFloat() },
    config = config,
    scrollable = { scrollState },
  )

// Pixels the list content has scrolled up behind the top bar. Once we're past the first item we're
// definitely fully scrolled, so report a saturating value to hold the blur at max.
fun LazyListState.topBarHazeOffset(): Float =
  if (firstVisibleItemIndex > 0) MAX_VALUE else firstVisibleItemScrollOffset.toFloat()

@Composable
@ReadOnlyComposable
fun Modifier.hazedTopBarContent(state: HazedTopBarState, innerPadding: PaddingValues): Modifier {
  val layoutDirection = LocalLayoutDirection.current
  val behavior = state.scrollBehavior
  val scrolling = if (behavior == null) this else nestedScroll(behavior.nestedScrollConnection)
  return if (state.enabled) {
    scrolling
      .hazeSource(state.hazeState)
      .padding(
        PaddingValues(
          start = innerPadding.calculateStartPadding(layoutDirection),
          end = innerPadding.calculateEndPadding(layoutDirection),
          bottom = innerPadding.calculateBottomPadding(),
        ),
      )
  } else {
    scrolling.padding(innerPadding)
  }
}

fun hazedTopBarContentPadding(state: HazedTopBarState, innerPadding: PaddingValues): PaddingValues =
  if (state.enabled) {
    PaddingValues(top = innerPadding.calculateTopPadding())
  } else {
    Zero
  }

/**
 * Spacer that fills the height of the blurred TopAppBar, or emits nothing when the effect is off.
 */
@Composable
fun HazedTopBarSpacing(state: HazedTopBarState, innerPadding: PaddingValues) {
  if (state.enabled) {
    VerticalSpacer(innerPadding.calculateTopPadding())
  }
}

/**
 * Full-screen blur overlay that activates when any [AktualAlertDialog] is showing. Place this in
 * the root layout on top of the main content but below the dialog window.
 */
@Composable
fun DialogBlurOverlay(modifier: Modifier = Modifier) {
  val blurConfig = LocalHazeConfig.current
  val dialogBlurState = LocalDialogBlurState.current
  val hazeState = LocalHazeState.current

  val progress =
    animateFloatAsState(
      targetValue = if (dialogBlurState.isActive && blurConfig.dialogs) 1f else 0f,
      animationSpec = DefaultAnimationSpec,
    )
  val visible by remember { derivedStateOf { progress.value > 0f } }

  SideEffect(visible) {
    // Only stop excluding these areas once the blur is totally gone
    if (!visible) {
      dialogBlurState.excludedFromBlur.clear()
    }
  }

  if (visible) {
    val excluded = dialogBlurState.excludedFromBlur
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .then(if (excluded.isEmpty()) Modifier else Modifier.clip(HoledShape(excluded)))
          .dialogBlur(hazeState, blurConfig) { progress.value },
    )
  }
}

/** The blur drawn behind dialogs, scaled by [progress] from none to fully applied. */
@Composable
fun Modifier.dialogBlur(
  state: HazeState,
  config: HazeConfig = LocalHazeConfig.current,
  progress: () -> Float = { 1f },
): Modifier =
  hazeBlur(
    input = HazeInput.Sources(state),
    style =
      blurStyle(
        colors.cardBackground,
        config.dialogBlurRadius,
        config.dialogBlurAlpha,
        progress = progress,
      ),
  )

// Shape covering the full composable area minus rectangular holes, used to punch the blur
// overlay out from behind expanded dropdown anchors so they appear unblurred.
private class HoledShape(private val holes: SnapshotStateMap<Any, Rect>) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val path =
      Path().apply {
        addRect(Rect(Zero, size))
        fillType = EvenOdd
        holes.values.forEach { addRect(it) }
      }
    return Outline.Generic(path)
  }
}

private val DefaultAnimationSpec = tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing)

private const val BarGlassTintAlpha = 0.15f

// Blur radius at the outer edge of a progressively blurred bar. Higher than the constant blur's
// default, since the strength tails off to nothing towards the content.
private val ProgressiveBarBlurRadius = 16.dp

// Full strength at the screen edge of each bar, fading to nothing at the edge facing the content
private val TopBarProgressive =
  HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f)

private val BottomBarProgressive =
  HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f)

private enum class BarPosition {
  Top,
  Bottom,
}

@Composable
private fun blurStyle(
  color: Color,
  radius: Dp,
  alpha: Float,
  progress: () -> Float = { 1f },
): HazeBlurStyle {
  // Read inside the style block so haze picks up changes without recomposing
  val currentProgress by rememberUpdatedState(progress)
  return remember(color, radius, alpha) {
    HazeBlurStyle {
      val p = currentProgress()
      blurRadius(radius * p)
      backgroundColor(color.copy(alpha = color.alpha * p))
      colorEffects(listOf(HazeColorEffect.tint(color.copy(alpha = alpha * p))))
    }
  }
}

// Blur only, with no background or tint: haze draws those flat across the whole bar rather than
// following the gradient on some platforms, so progressiveTint draws them instead
@Composable
private fun progressiveBlurStyle(
  progressive: HazeProgressive,
  progress: () -> Float = { 1f },
): HazeBlurStyle {
  val currentProgress by rememberUpdatedState(progress)
  return remember(progressive) {
    HazeBlurStyle {
      progressive(progressive)
      blurRadius(ProgressiveBarBlurRadius * currentProgress())
    }
  }
}

// Scrim over the blur that's strongest at the bar's screen edge and clear at the edge facing the
// content. Reads progress while drawing, so scrolling doesn't recompose.
private fun Modifier.progressiveTint(
  color: Color,
  alpha: Float,
  fadeDown: Boolean,
  progress: () -> Float = { 1f },
): Modifier = drawBehind {
  val strong = color.copy(alpha = alpha * progress())
  val clear = color.copy(alpha = 0f)
  val colors = if (fadeDown) listOf(strong, clear) else listOf(clear, strong)
  drawRect(Brush.verticalGradient(colors))
}

@Composable
private fun barGlassStyle(
  color: Color,
  config: HazeConfig,
  position: BarPosition,
  progress: () -> Float = { 1f },
): GlassStyle {
  val currentProgress by rememberUpdatedState(progress)
  return remember(color, config, position) {
    val base: GlassStyle =
      when (config.glassStyle) {
        Regular -> regular
        Clear -> clear
      }
    // Round only the edge facing the content, with continuous corners like iOS bars
    val radius = config.glassCornerRadius
    val shape =
      when (position) {
        Top -> ContinuousRoundedCornerShape(bottomStart = radius, bottomEnd = radius)
        Bottom -> ContinuousRoundedCornerShape(topStart = radius, topEnd = radius)
      }
    // Only set colors and shape, so the optics, lighting and edges come from the base style
    base then
      GlassStyle {
        val p = currentProgress()
        shape(shape)
        backgroundColor(color.copy(alpha = color.alpha * p))
        tint(color.copy(alpha = BarGlassTintAlpha * p))
        // Scrim shown where the platform can't blur, matching the bar's own fill
        fallbackColor(color)
        alpha(p)
      }
  }
}

@Immutable
data class HazeConfig(
  val appBarEffect: BarEffect = Default,
  val dialogs: Boolean = true,
  val barBlurRadius: Dp = 5.dp,
  val barBlurAlpha: Float = 0.5f,
  val dialogBlurRadius: Dp = 5.dp,
  val dialogBlurAlpha: Float = 0.5f,
  val glassStyle: BarGlassStyle = Default,
  val glassCornerRadius: Dp = 24.dp,
)

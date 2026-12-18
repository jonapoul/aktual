package aktual.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastSumBy
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable internal expect fun isScrollbarInteractionEnabled(): Boolean

@Composable
fun Modifier.scrollbar(
  state: LazyListState,
  autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
): Modifier = scrollbar(state = remember(state) { ScrollbarState(state) }, autoHide = autoHide)

/**
 * Insets the track by the top of [contentPadding] and by the app's bottom bars, for a list that
 * scrolls behind both.
 */
@Composable
fun Modifier.scrollbar(
  state: LazyListState,
  contentPadding: PaddingValues,
  autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
): Modifier =
  scrollbar(
    state = remember(state) { ScrollbarState(state) },
    autoHide = autoHide,
    padding = scrollbarPadding(top = contentPadding.calculateTopPadding()),
  )

@Composable
fun Modifier.verticalScrollWithBar(
  state: ScrollState = rememberScrollState(),
  autoHide: Boolean = false,
  enabled: Boolean = true,
  flingBehavior: FlingBehavior? = null,
  reverseScrolling: Boolean = false,
): Modifier =
  verticalScrollbar(state, autoHide).verticalScroll(state, enabled, flingBehavior, reverseScrolling)

/**
 * Insets the track by the top of [contentPadding] and by the app's bottom bars, for content that
 * scrolls behind both. Turn off [behindBottomBars] if the content already ends above them.
 */
@Composable
fun Modifier.verticalScrollWithBar(
  state: ScrollState,
  contentPadding: PaddingValues,
  autoHide: Boolean = false,
  enabled: Boolean = true,
  flingBehavior: FlingBehavior? = null,
  reverseScrolling: Boolean = false,
  behindBottomBars: Boolean = true,
): Modifier {
  val top = contentPadding.calculateTopPadding()
  return scrollbar(
      state = remember(state) { ScrollbarState(state, Vertical) },
      autoHide = autoHide,
      padding = if (behindBottomBars) scrollbarPadding(top) else PaddingValues(top = top),
    )
    .verticalScroll(state, enabled, flingBehavior, reverseScrolling)
}

@Composable
fun Modifier.verticalScrollbar(
  state: ScrollState = rememberScrollState(),
  autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
): Modifier =
  scrollbar(
    state = remember(state) { ScrollbarState(state, Vertical) },
    autoHide = autoHide,
  )

@Composable
fun Modifier.horizontalScrollWithBar(
  state: ScrollState = rememberScrollState(),
  autoHide: Boolean = false,
  enabled: Boolean = true,
  flingBehavior: FlingBehavior? = null,
  reverseScrolling: Boolean = false,
): Modifier =
  horizontalScrollbar(state, autoHide)
    .horizontalScroll(state, enabled, flingBehavior, reverseScrolling)

@Composable
fun Modifier.horizontalScrollbar(
  state: ScrollState = rememberScrollState(),
  autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
): Modifier =
  scrollbar(
    state = remember(state) { ScrollbarState(state, Horizontal) },
    autoHide = autoHide,
  )

@Composable
internal fun Modifier.scrollbar(
  state: ScrollbarState,
  autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
  padding: PaddingValues = Zero,
): Modifier {
  val interactionEnabled = isScrollbarInteractionEnabled()
  return this then ScrollbarElement(state, autoHide, interactionEnabled, padding)
}

// Keeps the scrollbar track clear of the bars drawn over scrolling content: the screen's top bar
// and the app's bottom bars
@Composable
private fun scrollbarPadding(top: Dp): PaddingValues =
  PaddingValues(top = top, bottom = bottomNavBarPadding() + LocalBottomSpacing.current)

private data class ScrollbarElement(
  private val scrollbarState: ScrollbarState,
  private val autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
  private val interactionEnabled: Boolean = false,
  private val padding: PaddingValues = Zero,
) : ModifierNodeElement<ScrollbarNode>() {
  override fun create() = ScrollbarNode(scrollbarState, autoHide, interactionEnabled, padding)

  override fun update(node: ScrollbarNode) {
    node.scrollbarState = scrollbarState
    node.autoHide = autoHide
    node.interactionEnabled = interactionEnabled
    node.padding = padding
  }

  override fun InspectorInfo.inspectableProperties() = Unit
}

private class ScrollbarNode(
  scrollbarState: ScrollbarState,
  autoHide: Boolean = SCROLLBAR_AUTO_HIDE_DEFAULT,
  interactionEnabled: Boolean = false,
  padding: PaddingValues = Zero,
) :
  Modifier.Node(),
  DrawModifierNode,
  CompositionLocalConsumerModifierNode,
  ObserverModifierNode,
  PointerInputModifierNode {
  var scrollbarState by mutableStateOf(scrollbarState)
  var autoHide by mutableStateOf(autoHide)
  var interactionEnabled by mutableStateOf(interactionEnabled)
  var padding by mutableStateOf(padding)

  // Based on styles.lightScrollbar, packages/desktop-client/src/style/styles.ts, but more opaque
  val scrollbarColor: Color
    get() = Color(0x80c8c8c8)

  private var fadeJob: Job? = null

  private val alpha = Animatable(1f)
  private val widthMultiplier = Animatable(1f)
  private var isHovered by mutableStateOf(false)

  private enum class GestureState {
    IDLE,
    CLICKING,
    DRAGGING,
  }

  private var gestureState by mutableStateOf(GestureState.IDLE)
  private var dragStartOffset: Offset? = null

  override fun onAttach() = showAndStartAutoFadeIfEnabled()

  override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
    if (!interactionEnabled) {
      if (pointerEvent.type == Press && pass == Initial) {
        showAndStartAutoFadeIfEnabled()
      }
      return
    }

    if (pass != Initial) return

    when (pointerEvent.type) {
      Press -> handlePress(pointerEvent, bounds)
      Move -> handleMove(pointerEvent, bounds)
      Release -> handleRelease()
      Exit -> handlePointerExit()
    }
  }

  private fun handlePress(event: PointerEvent, bounds: IntSize) {
    val position = event.changes.firstOrNull()?.position ?: return
    updateHoverState(position, bounds)

    if (isPointerOnThumb(position, bounds)) {
      event.changes.forEach { it.consume() }
      gestureState = CLICKING
      dragStartOffset = position
      showAndStartAutoFadeIfEnabled()
    } else if (isPointerOnScrollbar(position, bounds)) {
      event.changes.forEach { it.consume() }
      scrollToPosition(position, bounds, animated = true)
      showAndStartAutoFadeIfEnabled()
    }
  }

  private fun handleMove(event: PointerEvent, bounds: IntSize) {
    val position = event.changes.firstOrNull()?.position ?: return
    updateHoverState(position, bounds)

    if (gestureState == IDLE) return

    event.changes.forEach { it.consume() }

    if (gestureState == CLICKING) {
      gestureState = DRAGGING
      updateWidthMultiplier()
    }

    if (gestureState == DRAGGING) {
      scrollToPosition(position, bounds, animated = false)
    }
  }

  private fun handleRelease() {
    gestureState = IDLE
    dragStartOffset = null
    updateWidthMultiplier()
    if (!isHovered) {
      showAndStartAutoFadeIfEnabled()
    }
  }

  private fun updateHoverState(position: Offset, bounds: IntSize) {
    val shouldBeHovered = isPointerNearScrollbar(position, bounds)
    if (shouldBeHovered != isHovered) {
      isHovered = shouldBeHovered
      updateWidthMultiplier()

      if (isHovered) {
        fadeJob?.cancel()
      } else if (gestureState == IDLE) {
        showAndStartAutoFadeIfEnabled()
      }
    }
  }

  private fun updateWidthMultiplier() {
    val shouldBeExpanded = isHovered || gestureState == DRAGGING
    coroutineScope.launch {
      widthMultiplier.animateTo(
        targetValue = if (shouldBeExpanded) SCROLLBAR_HOVER_WIDTH_MULTIPLIER else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
      )
    }
  }

  private fun handlePointerExit() {
    if (isHovered) {
      isHovered = false
      updateWidthMultiplier() // Will stay expanded if dragging
      if (gestureState == IDLE) {
        showAndStartAutoFadeIfEnabled()
      }
    }
  }

  private fun isPointerNearScrollbar(position: Offset, bounds: IntSize): Boolean {
    val density = currentValueOf(LocalDensity)
    val proximityThresholdPx = with(density) { SCROLLBAR_HOVER_PROXIMITY.toPx() }
    return if (scrollbarState.orientation == Vertical) {
      position.x >= bounds.width - proximityThresholdPx
    } else {
      position.y >= bounds.height - proximityThresholdPx
    }
  }

  override fun onCancelPointerInput() {
    gestureState = IDLE
    dragStartOffset = null
    updateWidthMultiplier()
    if (!isHovered) {
      showAndStartAutoFadeIfEnabled()
    }
  }

  override fun onObservedReadsChanged() = showAndStartAutoFadeIfEnabled()

  private fun showAndStartAutoFadeIfEnabled() {
    fadeJob?.cancel()
    fadeJob = coroutineScope.launch {
      alpha.animateTo(1f)
      if (autoHide && !isHovered) {
        delay(SCROLLBAR_FADE_DELAY)
        if (!isHovered) {
          alpha.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessVeryLow))
        }
      }
    }
    observeChanges()
  }

  private fun observeChanges() = observeReads {
    autoHide
    scrollbarState.orientation
    scrollbarState.scrollPosition
  }

  private fun isPointerOnScrollbar(position: Offset, bounds: IntSize): Boolean {
    val density = currentValueOf(LocalDensity)
    val baseStrokeWidthPx = with(density) { SCROLLBAR_STROKE_WIDTH.toPx() }
    val strokeWidthPx = baseStrokeWidthPx * widthMultiplier.value
    return if (scrollbarState.orientation == Vertical) {
      position.x >= bounds.width - strokeWidthPx
    } else {
      position.y >= bounds.height - strokeWidthPx
    }
  }

  private fun isPointerOnThumb(position: Offset, bounds: IntSize): Boolean {
    if (!isPointerOnScrollbar(position, bounds)) return false

    val normalizedPosition = normalizedTrackPosition(position, bounds)

    val thumbStart = scrollbarState.scrollPosition
    val thumbEnd = thumbStart + scrollbarState.scrollbarSize

    return normalizedPosition in thumbStart..thumbEnd
  }

  private fun calculateTargetScroll(position: Offset, bounds: IntSize): Int {
    val normalizedPosition = normalizedTrackPosition(position, bounds).coerceIn(0f, 1f)

    val totalSize = scrollbarState.totalSize
    val viewportSize = scrollbarState.viewportSize
    val maxScroll = (totalSize - viewportSize).coerceAtLeast(0)
    val fraction = if (scrollbarState.isReversed) 1f - normalizedPosition else normalizedPosition
    return (fraction * maxScroll).toInt().coerceIn(0, maxScroll)
  }

  // Where the pointer sits along the track, from 0 at its start to 1 at its end
  private fun normalizedTrackPosition(position: Offset, bounds: IntSize): Float {
    val density = currentValueOf(LocalDensity)
    val [start, length] =
      with(density) { trackBounds(Size(bounds.width.toFloat(), bounds.height.toFloat())) }
    val along = if (scrollbarState.orientation == Vertical) position.y else position.x
    return if (length <= 0f) 0f else (along - start) / length
  }

  // Start offset and length of the track along the scroll axis, inset by the padding
  private fun Density.trackBounds(size: Size): Pair<Float, Float> {
    val padding = padding
    return if (scrollbarState.orientation == Vertical) {
      val top = padding.calculateTopPadding().toPx()
      val bottom = padding.calculateBottomPadding().toPx()
      top to (size.height - top - bottom).coerceAtLeast(0f)
    } else {
      val start = padding.calculateLeftPadding(Ltr).toPx()
      val end = padding.calculateRightPadding(Ltr).toPx()
      start to (size.width - start - end).coerceAtLeast(0f)
    }
  }

  private fun scrollToPosition(position: Offset, bounds: IntSize, animated: Boolean) {
    val targetScroll = calculateTargetScroll(position, bounds)

    coroutineScope.launch {
      if (animated) {
        scrollbarState.animateScrollTo(targetScroll)
      } else {
        val delta = targetScroll - scrollbarState.scrollPositionPx
        scrollbarState.scrollBy(delta.toFloat())
      }
    }
  }

  override fun ContentDrawScope.draw() {
    drawContent()
    if (scrollbarState.scrollbarSize == 0f) return
    val baseStrokeWidthPx = SCROLLBAR_STROKE_WIDTH.toPx()
    val strokeWidthPx = baseStrokeWidthPx * widthMultiplier.value
    val [trackStart, trackLength] = trackBounds(size)
    val thumbStart = trackStart + trackLength * scrollbarState.scrollPosition
    val thumbLength = trackLength * scrollbarState.scrollbarSize
    val scrollbarPosition =
      if (scrollbarState.orientation == Vertical) {
        Offset(size.width - strokeWidthPx, thumbStart)
      } else {
        Offset(thumbStart, size.height - strokeWidthPx)
      }
    val scrollbarSize =
      if (scrollbarState.orientation == Vertical) {
        Size(strokeWidthPx, thumbLength)
      } else {
        Size(thumbLength, strokeWidthPx)
      }
    val cornerRadius = CornerRadius(strokeWidthPx / 2f, strokeWidthPx / 2f)
    drawRoundRect(
      color = scrollbarColor,
      topLeft = scrollbarPosition,
      size = scrollbarSize,
      cornerRadius = cornerRadius,
      alpha = alpha.value,
      style = Fill,
    )
  }
}

private val SCROLLBAR_FADE_DELAY = 2.seconds
private val SCROLLBAR_STROKE_WIDTH = 5.dp
private val SCROLLBAR_HOVER_PROXIMITY = 32.dp
private const val SCROLLBAR_AUTO_HIDE_DEFAULT = true
private const val SCROLLBAR_HOVER_WIDTH_MULTIPLIER = 2.4f

@Stable
@Suppress("DataClassContainsFunctions")
internal data class ScrollbarState(private val delegate: ScrollableDelegate) {
  val orientation: Orientation
    get() = delegate.orientation

  val scrollbarSize: Float by computedStateOf {
    with(delegate) { if (viewportSize >= totalSize) 0f else viewportSize divByOrZero totalSize }
  }

  // Where the thumb starts along the track, flipped for reversed layouts that scroll from the end
  val scrollPosition: Float by computedStateOf {
    val position = delegate.scrollPosition divByOrZero delegate.totalSize
    if (delegate.isReversed) 1f - position - scrollbarSize else position
  }

  val totalSize: Int
    get() = delegate.totalSize

  val viewportSize: Int
    get() = delegate.viewportSize

  val scrollPositionPx: Int
    get() = delegate.scrollPosition

  val isReversed: Boolean
    get() = delegate.isReversed

  constructor(state: LazyListState) : this(LazyListStateScrollableDelegate(state))

  constructor(
    state: ScrollState,
    orientation: Orientation,
  ) : this(ScrollStateScrollableDelegate(state, orientation))

  suspend fun animateScrollTo(value: Int) {
    delegate.animateScrollTo(value)
  }

  suspend fun scrollBy(value: Float): Float {
    var consumed = 0f
    delegate.scroll { consumed = scrollBy(value) }
    return consumed
  }
}

internal sealed interface ScrollableDelegate : ScrollableState {
  val orientation: Orientation
  val isReversed: Boolean
  val scrollPosition: Int
  val viewportSize: Int
  val totalSize: Int

  suspend fun animateScrollTo(value: Int)
}

private data class LazyListStateScrollableDelegate(private val lazyListState: LazyListState) :
  ScrollableDelegate, ScrollableState by lazyListState {
  override val orientation
    get() = lazyListState.layoutInfo.orientation

  override val isReversed
    get() = lazyListState.layoutInfo.reverseLayout

  override val viewportSize by computedStateOf {
    with(lazyListState.layoutInfo) {
      if (orientation == Vertical) viewportSize.height else viewportSize.width
    }
  }

  private val averageItemSize by derivedStateOf {
    lazyListState.layoutInfo.visibleItemsInfo
      .takeIf { it.isNotEmpty() }
      ?.run { fastSumBy { it.size } / size } ?: 0
  }

  override val scrollPosition by computedStateOf {
    with(lazyListState) { averageItemSize * firstVisibleItemIndex + firstVisibleItemScrollOffset }
  }

  override val totalSize by computedStateOf {
    with(lazyListState.layoutInfo) {
      averageItemSize * totalItemsCount + beforeContentPadding + afterContentPadding
    }
  }

  override suspend fun animateScrollTo(value: Int) {
    val avgSize = averageItemSize
    if (avgSize == 0) return
    val targetIndex = value / avgSize
    val targetOffset = value % avgSize
    lazyListState.animateScrollToItem(targetIndex, targetOffset)
  }
}

private value class ScrollStateScrollableDelegate(
  private val scrollState: ScrollState,
  override val orientation: Orientation,
) : ScrollableDelegate, ScrollableState by scrollState {
  override val isReversed: Boolean
    get() = false

  override val scrollPosition: Int
    get() = scrollState.value

  override val viewportSize: Int
    get() = scrollState.viewportSize

  override val totalSize: Int
    get() = scrollState.maxValue + viewportSize

  override suspend fun animateScrollTo(value: Int) {
    scrollState.animateScrollTo(value)
  }
}

private infix fun Int.divByOrZero(other: Int) = if (other == 0) 0f else this / other.toFloat()

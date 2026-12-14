package aktual.budget.reports.ui.dashboard

import aktual.budget.model.WidgetId
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// The dragged card follows the pointer, drawn over the others, and takes another card's place once
// its middle is past that one's. Positions are in the grid layout's own space. Slots are written
// during placement, so they're plain fields rather than state
@Stable
internal class GridDragState(
  private val reorder: DashboardReorderState,
  private val scrollState: ScrollState,
  private val scope: CoroutineScope,
) : CardDrag {
  var dragged by mutableStateOf<WidgetId?>(null)
    private set

  // The dragged card while it's under a pointer, before it settles into its slot
  var held by mutableStateOf<WidgetId?>(null)
    private set

  var position by mutableStateOf(Offset.Zero)
    private set

  private var slots = emptyMap<WidgetId, IntRect>()
  private var slotsOrder: List<WidgetId>? = null
  private var coordinates: LayoutCoordinates? = null
  private var viewport = Rect.Zero
  private var grabY = 0f

  fun place(order: List<WidgetId>, slots: Map<WidgetId, IntRect>, coordinates: LayoutCoordinates?) {
    this.slots = slots
    slotsOrder = order
    if (coordinates != null) this.coordinates = coordinates
  }

  // The scrolling area in window coordinates, leaving out the top bar drawn over it
  fun placeViewport(coordinates: LayoutCoordinates, topInset: Float) {
    val bounds = coordinates.boundsInWindow()
    viewport = bounds.copy(top = bounds.top + topInset)
  }

  fun pickUp(id: WidgetId, grabY: Float): Boolean {
    val slot = slots[id]
    if (dragged != null || slot == null) return false
    position = slot.topLeft.toOffset()
    this.grabY = grabY
    dragged = id
    held = id
    return true
  }

  // Within a row or column, the card has to pass the other's middle before they swap, otherwise a
  // small card dragged onto a big one would swap straight back
  fun dragBy(id: WidgetId, delta: Offset) {
    if (dragged != id) return
    position += delta
    val order = reorder.order
    if (slotsOrder != order) return
    val slot = slots[id] ?: return
    val center = position.round() + slot.size.center
    val target = order.find { it != id && slots[it]?.contains(center) == true } ?: return
    val targetSlot = slots.getValue(target)
    val from = order.indexOf(id)
    val to = order.indexOf(target)
    val isPastMiddle =
      when {
        targetSlot.top == slot.top ->
          if (to > from) center.x > targetSlot.center.x else center.x < targetSlot.center.x
        targetSlot.left == slot.left ->
          if (to > from) center.y > targetSlot.center.y else center.y < targetSlot.center.y
        else -> true
      }
    if (isPastMiddle) reorder.move(id, to)
  }

  // Scrolls faster the further past the edge the pointer is. The card moves with the content so it
  // stays under the pointer
  suspend fun autoScroll(id: WidgetId, edge: Float, speed: Float) {
    var lastFrame = withFrameNanos { it }
    while (held == id) {
      val frame = withFrameNanos { it }
      val seconds = (frame - lastFrame) / NANOS_PER_SECOND
      lastFrame = frame
      val factor = edgeFactor(edge)
      if (factor != 0f) {
        val scrolled = scrollState.scrollBy(factor * speed * seconds)
        dragBy(id, Offset(0f, scrolled))
      }
    }
  }

  private fun edgeFactor(edge: Float): Float {
    val coordinates = coordinates?.takeIf { it.isAttached } ?: return 0f
    val y = coordinates.positionInWindow().y + position.y + grabY
    return when {
      y < viewport.top + edge -> -((viewport.top + edge - y) / edge).coerceAtMost(1f)
      y > viewport.bottom - edge -> ((y - viewport.bottom + edge) / edge).coerceAtMost(1f)
      else -> 0f
    }
  }

  override fun dropHeld() {
    held?.let(::drop)
  }

  fun drop(id: WidgetId) {
    if (held != id) return
    held = null
    scope.launch {
      val slot = slots[id]
      if (slot != null) {
        animate(
          typeConverter = Offset.VectorConverter,
          initialValue = position,
          targetValue = slot.topLeft.toOffset(),
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        ) { value, _ ->
          position = value
        }
      }
      dragged = null
    }
  }
}

// While editing, a long press on the card picks it up to drag it
internal fun Modifier.gridReorderHandle(
  state: GridDragState,
  id: WidgetId,
  haptics: HapticFeedback,
): Modifier =
  pointerInput(state, id) {
    detectDragGesturesAfterLongPress(
      onDragStart = { offset ->
        if (state.pickUp(id, offset.y)) haptics.performHapticFeedback(LongPress)
      },
      onDragEnd = { state.drop(id) },
      onDragCancel = { state.drop(id) },
      onDrag = { change, delta ->
        change.consume()
        state.dragBy(id, delta)
      },
    )
  }

private const val NANOS_PER_SECOND = 1_000_000_000f

package aktual.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach

/**
 * Reports where each press landed to [onPress], so a menu can open there. Right-clicks go to
 * [onSecondaryPress] and long-presses to [onLongPress], without the content seeing a click.
 */
fun Modifier.menuPress(
  onPress: (Offset) -> Unit,
  onSecondaryPress: () -> Unit,
  onLongPress: (() -> Unit)? = null,
): Modifier =
  pointerInput(onPress, onSecondaryPress, onLongPress) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPress()
        val down = event.changes.first()
        onPress(down.position)
        if (event.buttons.isSecondaryPressed) {
          event.changes.fastForEach { it.consume() }
          onSecondaryPress()
        } else if (onLongPress != null && isLongPress(down)) {
          onLongPress()
          consumeUntilReleased()
        }
      }
    }
  }

private suspend fun AwaitPointerEventScope.awaitPress(): PointerEvent {
  while (true) {
    val event = awaitPointerEvent(Initial)
    if (event.type == Press && event.changes.isNotEmpty()) return event
  }
}

// False once the pointer lifts, moves too far, or is joined by another
private suspend fun AwaitPointerEventScope.isLongPress(down: PointerInputChange): Boolean =
  withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
    do {
      val change = awaitPointerEvent(Initial).changes.singleOrNull()
    } while (
      change != null &&
        change.pressed &&
        (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
    )
  } == null

private suspend fun AwaitPointerEventScope.consumeUntilReleased() {
  do {
    val event = awaitPointerEvent(Initial)
    event.changes.fastForEach { it.consume() }
  } while (event.changes.fastAny { it.pressed })
}

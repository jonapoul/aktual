package aktual.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.fastForEach

/**
 * Reports where each press landed to [onPress], so a menu can open there. Right-clicks go to
 * [onSecondaryPress] before the content sees them.
 */
fun Modifier.menuPress(onPress: (Offset) -> Unit, onSecondaryPress: () -> Unit): Modifier =
  pointerInput(onPress, onSecondaryPress) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPointerEvent(Initial)
        if (event.type != Press) continue
        event.changes.firstOrNull()?.let { onPress(it.position) }
        if (event.buttons.isSecondaryPressed) {
          event.changes.fastForEach { it.consume() }
          onSecondaryPress()
        }
      }
    }
  }

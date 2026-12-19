package aktual.core.ui

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

// Hovering only happens with a mouse, so touch goes straight from Idle to Pressed
enum class InteractionState {
  Idle,
  Hovered,
  Pressed;

  fun <T> pick(idle: T, hovered: T, pressed: T): T =
    when (this) {
      Idle -> idle
      Hovered -> hovered
      Pressed -> pressed
    }
}

@Composable
fun InteractionSource.collectInteractionState(): InteractionState {
  val isPressed by collectIsPressedAsState()
  val isHovered by collectIsHoveredAsState()
  return when {
    isPressed -> Pressed
    isHovered -> Hovered
    else -> Idle
  }
}

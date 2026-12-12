package aktual.core.ui

import aktual.core.ui.AktualTheme.colors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * An [AmountKeypad] for a full screen, which slides up along the bottom of the window while
 * [isVisible]. It covers the bottom status bar and keeps clear of the system navigation bar.
 * [onHeightChange] gets its height, so the screen can leave room to scroll its content clear of it.
 * In previews it's drawn in place instead.
 */
@Composable
fun DockedKeypad(
  isVisible: Boolean,
  state: TextFieldState,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
  canFinish: Boolean = true,
  onToggleSign: (() -> Unit)? = null,
  onPaste: (String) -> Unit = state::pasteAmount,
  onHeightChange: (Dp) -> Unit = {},
) {
  val keypad: @Composable (Modifier) -> Unit = { keypadModifier ->
    DockedKeypadContent(
      modifier = keypadModifier,
      state = state,
      onDone = onDone,
      canFinish = canFinish,
      onToggleSign = onToggleSign,
      onPaste = onPaste,
    )
  }

  if (isInPreview()) {
    if (isVisible) keypad(modifier)
    return
  }

  val density = LocalDensity.current
  RootOverlayContent {
    AnimatedVisibility(
      visible = isVisible,
      enter = slideInVertically { it },
      exit = slideOutVertically { it },
      content = {
        keypad(modifier.onSizeChanged { onHeightChange(with(density) { it.height.toDp() }) })
      },
    )
  }
}

@Composable
private fun DockedKeypadContent(
  state: TextFieldState,
  onDone: () -> Unit,
  canFinish: Boolean,
  onToggleSign: (() -> Unit)?,
  onPaste: (String) -> Unit,
  modifier: Modifier = Modifier,
) =
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(colors.cardBackground)
        // an empty pointer input stops clicks reaching the content underneath
        .pointerInput(Unit) {}
        .sideNavBarPadding(),
  ) {
    AmountKeypad(
      modifier = Modifier.fillMaxWidth().padding(DockedKeypadPadding),
      state = state,
      onDone = onDone,
      canFinish = canFinish,
      onToggleSign = onToggleSign,
      onPaste = onPaste,
    )
    BottomSpacing(height = 0.dp)
  }

private val DockedKeypadPadding = 8.dp

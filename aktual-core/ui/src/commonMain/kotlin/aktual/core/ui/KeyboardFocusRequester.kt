package aktual.core.ui

import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Returns a [FocusRequester] which focuses the text field and shows the system keyboard. Inside an
 * [AktualModalBottomSheet] it waits for the sheet to finish sliding in, so the keyboard doesn't
 * race the sheet's animation. Elsewhere it focuses straight away and shows the keyboard after the
 * given [keyboardDelay]. Make sure to pass this into the [androidx.compose.ui.focus.focusRequester]
 * modifier on the TextField in question.
 */
@Composable
fun keyboardFocusRequester(
  keyboard: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current,
  keyboardDelay: Duration = KEYBOARD_SHOW_DELAY,
): FocusRequester {
  val focusRequester = remember { FocusRequester() }
  val sheetState = LocalSheetState.current

  LaunchedEffect(focusRequester, sheetState) {
    if (sheetState == null) {
      focusRequester.requestFocus()
      delay(keyboardDelay)
    } else {
      // Focusing can raise the keyboard by itself, so hold that back too until the sheet settles
      snapshotFlow { sheetState.isSettledOpen() }.first { it }
      focusRequester.requestFocus()
    }
    keyboard?.show()
  }

  return focusRequester
}

private fun SheetState.isSettledOpen() = currentValue != Hidden && currentValue == targetValue

/** The state of the enclosing [AktualModalBottomSheet], if any */
internal val LocalSheetState = compositionLocalOf<SheetState?> { null }

private val KEYBOARD_SHOW_DELAY = 1000.milliseconds

package aktual.core.ui

import aktual.theme.isLight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color

@Composable
actual fun SetStatusBarColors(statusBarColor: Color, navigationBarColor: Color) {
  val statusBar = LocalStatusBar.current ?: return
  SideEffect(statusBar, statusBarColor) { statusBar.setDarkText(statusBarColor.isLight()) }
}

// navigationBars only has the home indicator at the bottom, and displayCutout only pads one side.
// Scaffolds pad both, like iOS apps do
internal actual val WindowInsets.Companion.sideBars: WindowInsets
  @Composable get() = safeDrawing

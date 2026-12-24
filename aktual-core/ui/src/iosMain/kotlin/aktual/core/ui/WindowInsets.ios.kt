package aktual.core.ui

import aktual.theme.isLight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color

@Composable
actual fun SetStatusBarColors(statusBarColor: Color, navigationBarColor: Color) {
  val statusBar = LocalStatusBar.current ?: return
  SideEffect(statusBar, statusBarColor) { statusBar.setDarkText(statusBarColor.isLight()) }
}

// navigationBars only has the home indicator at the bottom
internal actual val WindowInsets.Companion.sideBars: WindowInsets
  @Composable get() = displayCutout

package aktual.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color

@Stable
@Composable
actual fun SetStatusBarColors(statusBarColor: Color, navigationBarColor: Color) = Unit

internal actual val WindowInsets.Companion.sideBars: WindowInsets
  @Composable get() = navigationBars

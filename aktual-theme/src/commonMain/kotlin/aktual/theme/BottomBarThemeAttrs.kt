package aktual.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
value class BottomBarThemeAttrs(
  val shouldHazeOnRootLevel: Boolean,
  val background: Colors.() -> Color,
  val foreground: Colors.() -> Color,
)

package aktual.core.ui

import aktual.theme.Colors
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun SetStatusBarColors(colors: Colors) =
  SetStatusBarColors(statusBarColor = colors.backgroundPage, navigationBarColor = Transparent)

@Composable internal expect fun SetStatusBarColors(statusBarColor: Color, navigationBarColor: Color)

@Composable
fun bottomNavBarPadding(): Dp =
  WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

val LocalBottomSpacing = compositionLocalOf { 0.dp }

@Composable
fun BottomSpacing(modifier: Modifier = Modifier, height: Dp = LocalBottomSpacing.current) {
  val navBar = bottomNavBarPadding()
  VerticalSpacer(modifier = modifier, height = navBar + height)
}

/**
 * What takes up the sides of the screen when a phone is in landscape: the system nav buttons on
 * Android, or the notch on iOS.
 */
internal expect val WindowInsets.Companion.sideBars: WindowInsets
  @Composable get

/** Keeps clear of the [sideBars]. [BottomSpacing] covers the nav buttons at the bottom. */
@Composable
fun Modifier.sideNavBarPadding(): Modifier =
  windowInsetsPadding(WindowInsets.sideBars.only(Horizontal))

/**
 * Draws [color] behind the [sideBars] when they're beside this element at the start of the screen.
 * They're outside its bounds, since [sideNavBarPadding] keeps it clear of them.
 */
@Composable
fun Modifier.startNavBarBackground(color: Color): Modifier {
  val sideBars = WindowInsets.sideBars
  return drawBehind {
    if (layoutDirection == Ltr) {
      val width = sideBars.getLeft(this, layoutDirection).toFloat()
      drawRect(color, topLeft = Offset(-width, 0f), size = Size(width, size.height))
    } else {
      val width = sideBars.getRight(this, layoutDirection).toFloat()
      drawRect(color, topLeft = Offset(size.width, 0f), size = Size(width, size.height))
    }
  }
}

/**
 * Pads for the part of the keyboard that overlaps this element, when there's something below it
 * that the keyboard covers first.
 */
// Not recalculateWindowInsets(), which measures its content while placing it. A scrolling list in
// there isn't remeasured when its items grow, so it can't scroll to the new ones
@Composable
fun Modifier.overlappingImePadding(): Modifier {
  var spaceBelow by remember { mutableIntStateOf(0) }
  return onGloballyPositioned { coordinates ->
      val bottom = coordinates.positionInRoot().y.roundToInt() + coordinates.size.height
      spaceBelow = (coordinates.findRootCoordinates().size.height - bottom).coerceAtLeast(0)
    }
    .consumeWindowInsets(WindowInsets(bottom = spaceBelow))
    .imePadding()
}

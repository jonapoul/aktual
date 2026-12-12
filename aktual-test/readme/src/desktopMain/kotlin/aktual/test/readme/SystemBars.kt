package aktual.test.readme

import aktual.core.ui.AktualTheme.colors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lays [content] out as if it's behind [StatusBar] and [NavigationBar], like on a phone. */
@OptIn(InternalComposeUiApi::class)
@Composable
internal fun WithSystemBarInsets(content: @Composable () -> Unit) {
  val density = LocalDensity.current
  val insets =
    remember(density) {
      with(density) {
        val top = STATUS_BAR_HEIGHT.roundToPx()
        val bottom = NAVIGATION_BAR_HEIGHT.roundToPx()
        object : PlatformWindowInsets {
          override val statusBars = PlatformInsets(top = top)
          override val navigationBars = PlatformInsets(bottom = bottom)
          override val systemBars = PlatformInsets(top = top, bottom = bottom)
        }
      }
    }
  CompositionLocalProvider(LocalPlatformWindowInsets provides insets, content = content)
}

@Composable
internal fun StatusBar(modifier: Modifier = Modifier) {
  val color = colors.pageText
  Row(
    modifier = modifier.fillMaxWidth().height(STATUS_BAR_HEIGHT).padding(horizontal = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = CenterVertically,
  ) {
    StatusBarText("10:15", color, Modifier.weight(1f))
    Canvas(Modifier.size(width = 17.dp, height = 13.dp)) { drawWifi(color) }
    Canvas(Modifier.size(width = 15.dp, height = 13.dp)) { drawSignal(color) }
    Canvas(Modifier.size(width = 8.dp, height = 14.dp)) { drawBattery(color) }
    StatusBarText("100%", color)
  }
}

@Composable
private fun StatusBarText(text: String, color: Color, modifier: Modifier = Modifier) {
  Text(
    modifier = modifier,
    text = text,
    color = color,
    fontSize = 14.sp,
    fontWeight = Medium,
    maxLines = 1,
  )
}

/** Three-button navigation: back, home and recents. */
@Composable
internal fun NavigationBar(modifier: Modifier = Modifier) {
  val color = colors.pageText.copy(alpha = 0.6f)
  Row(
    modifier = modifier.fillMaxWidth().height(NAVIGATION_BAR_HEIGHT),
    horizontalArrangement = Arrangement.spacedBy(76.dp, CenterHorizontally),
    verticalAlignment = CenterVertically,
  ) {
    Canvas(Modifier.size(14.dp)) { drawBack(color) }
    Canvas(Modifier.size(14.dp)) { drawHome(color) }
    Canvas(Modifier.size(14.dp)) { drawRecents(color) }
  }
}

private fun DrawScope.drawWifi(color: Color) {
  val stroke = Stroke(width = 1.8.dp.toPx(), cap = Round)
  val center = Offset(size.width / 2, size.height - 1.5.dp.toPx())
  drawCircle(color, radius = 1.5.dp.toPx(), center = center)
  for (radius in listOf(4.5.dp, 8.dp, 11.dp)) {
    val r = radius.toPx()
    drawArc(
      color = color,
      startAngle = 225f,
      sweepAngle = 90f,
      useCenter = false,
      topLeft = Offset(center.x - r, center.y - r),
      size = Size(r * 2, r * 2),
      style = stroke,
    )
  }
}

private fun DrawScope.drawSignal(color: Color) {
  val barWidth = 2.4.dp.toPx()
  val gap = (size.width - barWidth * SIGNAL_BARS) / (SIGNAL_BARS - 1)
  repeat(SIGNAL_BARS) { i ->
    val barHeight = size.height * (i + 1) / SIGNAL_BARS
    drawRoundRect(
      color = color,
      topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
      size = Size(barWidth, barHeight),
      cornerRadius = CornerRadius(1.dp.toPx()),
    )
  }
}

private fun DrawScope.drawBattery(color: Color) {
  val capWidth = 3.5.dp.toPx()
  val capHeight = 1.5.dp.toPx()
  drawRect(
    color = color,
    topLeft = Offset((size.width - capWidth) / 2, 0f),
    size = Size(capWidth, capHeight),
  )
  drawRoundRect(
    color = color,
    topLeft = Offset(0f, capHeight),
    size = Size(size.width, size.height - capHeight),
    cornerRadius = CornerRadius(1.5.dp.toPx()),
  )
}

private fun DrawScope.drawBack(color: Color) {
  val path =
    Path().apply {
      moveTo(size.width, 0f)
      lineTo(size.width, size.height)
      lineTo(0f, size.height / 2)
      close()
    }
  drawPath(path, color, style = Stroke(NAV_STROKE.toPx(), join = Round))
}

private fun DrawScope.drawHome(color: Color) =
  drawRoundRect(
    color = color,
    cornerRadius = CornerRadius(3.dp.toPx()),
    style = Stroke(NAV_STROKE.toPx()),
  )

private fun DrawScope.drawRecents(color: Color) {
  for (y in listOf(0f, size.height / 2, size.height)) {
    drawLine(color, Offset(0f, y), Offset(size.width, y), NAV_STROKE.toPx(), Round)
  }
}

private val STATUS_BAR_HEIGHT = 48.dp
private val NAVIGATION_BAR_HEIGHT = 48.dp
private val NAV_STROKE = 1.3.dp
private const val SIGNAL_BARS = 4

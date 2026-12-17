package aktual.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.Gray
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Draws [text] as large as fits, up to [maxTextSize]. [resolveSize] can pick another size given the
 * largest that fits, or null to leave the text out.
 */
@Composable
fun ScaleToFitText(
  text: String,
  modifier: Modifier = Modifier,
  style: TextStyle = LocalTextStyle.current,
  maxLines: Int = 1,
  color: Color = Unspecified,
  minTextSize: TextUnit = 0.sp,
  maxTextSize: TextUnit = ScaleToFitMaxSize,
  resolveSize: @Composable (fit: TextUnit) -> TextUnit? = { it },
) {
  val redacted = text.redacted()
  BoxWithConstraints(modifier = modifier, contentAlignment = Center) {
    val density = LocalDensity.current
    val maxWidthPx = with(density) { maxWidth.toPx().roundToInt() }
    val maxHeightPx = with(density) { maxHeight.toPx().roundToInt() }
    val measurer = rememberTextMeasurer()

    val fit =
      remember(
        measurer,
        redacted,
        style,
        maxLines,
        minTextSize,
        maxTextSize,
        maxWidthPx,
        maxHeightPx,
      ) {
        largestFit(minTextSize, maxTextSize) { size ->
          val result =
            measurer.measure(
              text = redacted,
              style = style.copy(fontSize = size),
              constraints = Constraints(maxWidth = maxWidthPx, maxHeight = maxHeightPx),
              maxLines = maxLines,
            )
          !result.hasVisualOverflow &&
            result.size.width < maxWidthPx &&
            result.size.height < maxHeightPx
        }
      }

    val fontSize = resolveSize(fit) ?: return@BoxWithConstraints
    Text(
      modifier = Modifier.wrapContentSize(),
      text = redacted,
      style = style,
      maxLines = maxLines,
      color = color,
      fontSize = fontSize,
    )
  }
}

private fun largestFit(min: TextUnit, max: TextUnit, fits: (TextUnit) -> Boolean): TextUnit {
  if (fits(max)) return max
  var minSize = min.value
  var maxSize = max.value
  var fit = min
  while (minSize <= maxSize) {
    val midSize = (minSize + maxSize) / 2f
    if (fits(midSize.sp)) {
      minSize = midSize + SIZE_ITERATOR
      fit = midSize.sp
    } else {
      maxSize = midSize - SIZE_ITERATOR
    }
  }
  return fit
}

val ScaleToFitMaxSize = 100.sp
private const val SIZE_ITERATOR = 0.5f

@Preview
@Composable
private fun PreviewScaleToFitText() {
  Column {
    ScaleToFitText(
      modifier =
        Modifier.height(100.dp).width(500.dp).background(Gray).border(width = 1.dp, color = Blue),
      text = "Hello world 100x500",
    )

    ScaleToFitText(
      modifier =
        Modifier.height(30.dp).width(500.dp).background(Gray).border(width = 1.dp, color = Red),
      text = "Hello world 30x500",
    )

    Row {
      ScaleToFitText(
        modifier =
          Modifier.height(100.dp)
            .width(100.dp)
            .background(Gray)
            .border(width = 1.dp, color = Green),
        text = "Hello world 100x100",
      )
      ScaleToFitText(
        modifier = Modifier.size(12.dp).background(Gray).border(width = 1.dp, color = Yellow),
        text = "15.dp",
      )
      ScaleToFitText(
        modifier =
          Modifier.height(100.dp).weight(1f).background(Gray).border(width = 1.dp, color = Cyan),
        text = "Hello world weighted but loads more text here and here's some more",
      )
    }
  }
}

package aktual.about.ui.storage

import aktual.core.ui.ColorParameters
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun DonutChart(slices: ImmutableList<PieSlice>, modifier: Modifier = Modifier) {
  val visible = remember(slices) { slices.filter { it.value > 0f }.toImmutableList() }
  val total = remember(visible) { visible.sumOf { it.value.toDouble() }.toFloat() }

  Canvas(modifier = modifier) {
    if (total > 0f) drawDonut(visible, total)
  }
}

@Immutable internal data class PieSlice(val value: Float, val color: Color)

private fun DrawScope.drawDonut(slices: ImmutableList<PieSlice>, total: Float) {
  val strokeWidthPx = min(size.width, size.height) * DONUT_STROKE_FRACTION
  val inset = strokeWidthPx / 2f
  val rect =
    Rect(left = inset, top = inset, right = size.width - inset, bottom = size.height - inset)
  val gap = if (slices.size > 1) GAP_DEGREES else 0f
  var startAngle = -90f

  slices.fastForEach { slice ->
    val sweep = 360f * slice.value / total
    drawArc(
      color = slice.color,
      startAngle = startAngle + gap / 2f,
      sweepAngle = (sweep - gap).coerceAtLeast(MIN_SWEEP_DEGREES),
      useCenter = false,
      topLeft = rect.topLeft,
      size = rect.size,
      style = Stroke(width = strokeWidthPx),
    )
    startAngle += sweep
  }
}

internal const val DONUT_STROKE_FRACTION = 0.13f
private const val GAP_DEGREES = 2f
private const val MIN_SWEEP_DEGREES = 0.5f

@Preview
@Composable
private fun PreviewDonutChart(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    val pieColors = rememberDistinctColors(count = 5)
    DonutChart(
      modifier = Modifier.size(240.dp),
      slices =
        pieColors
          .mapIndexed { index, color -> PieSlice((index + 1).toFloat(), color) }
          .toImmutableList(),
    )
  }

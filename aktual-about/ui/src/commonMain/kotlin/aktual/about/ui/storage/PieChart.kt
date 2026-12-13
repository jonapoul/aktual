package aktual.about.ui.storage

import aktual.core.ui.NoScreenshot
import aktual.core.ui.ColorParameters
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.lerp
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

@Composable
internal fun PieChart(slices: ImmutableList<PieSlice>, modifier: Modifier = Modifier) {
  val target = remember(slices) { slices.toArcs() }
  var from by remember { mutableStateOf(target) }
  var to by remember { mutableStateOf(target) }
  val progress = remember { Animatable(1f) }

  // Slices grow, shrink and recolour from wherever the last animation left them
  LaunchedEffect(target) {
    if (target == to) return@LaunchedEffect
    from = blend(from, to, progress.value)
    to = target
    progress.snapTo(0f)
    progress.animateTo(1f, tween(ANIMATION_MILLIS))
  }

  Canvas(modifier = modifier) { drawPie(blend(from, to, progress.value)) }
}

/** [key] matches slices across updates so the chart can animate between them */
@Immutable internal data class PieSlice(val key: Any, val value: Float, val color: Color)

@Immutable private data class Arc(val key: Any, val fraction: Float, val color: Color)

private fun List<PieSlice>.toArcs(): List<Arc> {
  val total = sumOf { it.value.toDouble() }.toFloat()
  if (total <= 0f) return emptyList()
  return map { Arc(it.key, it.value / total, it.color) }
}

/**
 * Arcs part way between [from] and [to]. Ones only in [from] shrink to nothing in their old place,
 * ones only in [to] grow from nothing.
 */
private fun blend(from: List<Arc>, to: List<Arc>, t: Float): List<Arc> {
  if (t >= 1f) return to
  val toByKey = to.associateBy { it.key }
  val fromByKey = from.associateBy { it.key }
  val order = to.map { it.key }.toMutableList()
  from.forEachIndexed { index, arc ->
    if (arc.key !in toByKey) {
      val before = from.subList(0, index).lastOrNull { it.key in order }?.key
      order.add(if (before == null) 0 else order.indexOf(before) + 1, arc.key)
    }
  }
  return order.mapNotNull { key ->
    val start = fromByKey[key]
    val end = toByKey[key]
    val color = end?.color ?: start?.color ?: return@mapNotNull null
    Arc(
      key = key,
      fraction = lerp(start?.fraction ?: 0f, end?.fraction ?: 0f, t),
      color = lerp(start?.color ?: color, end?.color ?: color, t),
    )
  }
}

private fun DrawScope.drawPie(arcs: List<Arc>) {
  val strokeWidthPx = min(size.width, size.height) * PIE_STROKE_FRACTION
  val inset = strokeWidthPx / 2f
  val rect =
    Rect(left = inset, top = inset, right = size.width - inset, bottom = size.height - inset)
  val visible = arcs.count { it.fraction > 0f }
  val gap = if (visible > 1) GAP_DEGREES else 0f
  var startAngle = -90f

  arcs.fastForEach { arc ->
    val sweep = 360f * arc.fraction
    // Scale the gap down with the arc so a slice can shrink smoothly to nothing
    val arcGap = min(gap, sweep)
    if (sweep - arcGap > 0f) {
      drawArc(
        color = arc.color,
        startAngle = startAngle + arcGap / 2f,
        sweepAngle = (sweep - arcGap).coerceAtLeast(MIN_SWEEP_DEGREES),
        useCenter = false,
        topLeft = rect.topLeft,
        size = rect.size,
        style = Stroke(width = strokeWidthPx),
      )
    }
    startAngle += sweep
  }
}

internal const val PIE_STROKE_FRACTION = 0.13f
private const val GAP_DEGREES = 2f
private const val MIN_SWEEP_DEGREES = 0.5f
private const val ANIMATION_MILLIS = 500

@Preview
@Composable
private fun PreviewPieChart(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    val pieColors = rememberDistinctColors(count = 5)
    PieChart(
      modifier = Modifier.size(240.dp),
      slices =
        pieColors
          .mapIndexed { index, color -> PieSlice(index, (index + 1).toFloat(), color) }
          .toImmutableList(),
    )
  }

/** Run in interactive mode to watch slices get deleted, shrink and come back */
@NoScreenshot
@Preview
@Composable
private fun PreviewAnimatedPieChart(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    val pieColors = rememberDistinctColors(count = 5)
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
      while (true) {
        delay(500.milliseconds)
        step = (step + 1) % PREVIEW_STEPS
      }
    }

    val slices =
      remember(pieColors, step) {
        pieColors
          .mapIndexedNotNull { index, color ->
            when (step) {
              1 if index == 2 -> null
              2 if index == 2 || index == 4 -> null
              2 if index == 0 -> PieSlice(index, 0.2f, color)
              else -> PieSlice(index, (index + 1).toFloat(), color)
            }
          }
          .toImmutableList()
      }

    PieChart(modifier = Modifier.size(240.dp), slices = slices)
  }

private const val PREVIEW_STEPS = 3

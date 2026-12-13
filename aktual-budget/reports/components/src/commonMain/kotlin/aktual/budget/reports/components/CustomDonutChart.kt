package aktual.budget.reports.components

import aktual.budget.reports.vm.CustomMetric
import aktual.core.model.Percent
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.fontFamily
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.formattedText
import aktual.core.ui.isInPreview
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring.StiffnessMediumLow
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment.Companion.Center
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType.Companion.SegmentTick
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.MeasuringContext
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.pie.PieChart
import com.patrykandpatrick.vico.compose.pie.PieChartHost
import com.patrykandpatrick.vico.compose.pie.PieSize
import com.patrykandpatrick.vico.compose.pie.data.PieChartModel
import com.patrykandpatrick.vico.compose.pie.data.PieChartModelProducer
import com.patrykandpatrick.vico.compose.pie.data.PieValueFormatter
import com.patrykandpatrick.vico.compose.pie.data.pieModel
import com.patrykandpatrick.vico.compose.pie.rememberPieChart
import com.patrykandpatrick.vico.compose.pie.rememberPieRotationState
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * packages/desktop-client/src/components/reports/graphs/DonutGraph.tsx: one slice per group, or per
 * interval when grouped by interval. Slices come from [donutSlices], so none are negative.
 *
 * With a [selected] slice, it's pushed out, the others fade and its details show in the hole.
 * Tapping or hovering over another slice passes it to [onSelect], and tapping the selected one
 * drills down.
 */
@Composable
internal fun CustomDonutChart(
  slices: ImmutableList<CustomBar>,
  metric: CustomMetric,
  modifier: Modifier = Modifier,
  selected: Int? = null,
  onSelect: (Int) -> Unit = {},
  onDrilldown: OnDrilldown? = null,
) {
  val compact = LocalCompactChart.current
  val modelProducer = remember { PieChartModelProducer() }
  if (isInPreview()) {
    runBlocking { modelProducer.populateSlices(slices, metric) }
  } else {
    LaunchedEffect(slices, metric) { modelProducer.populateSlices(slices, metric) }
  }

  val values = remember(slices, metric) { slices.map { it.amount.plotted(metric).toDouble() } }
  val emphasis = rememberEmphasis(slices.size, selected)

  val labelColor = colors.reportsInnerLabel
  val label =
    if (compact) {
      null
    } else {
      PieChart.SliceLabel.Inside(
        rememberTextComponent(
          style =
            TextStyle(color = labelColor, fontFamily = fontFamily, fontSize = textSizes.small),
        ),
      )
    }
  val sliceProvider =
    remember(slices, values, label, emphasis, selected != null) {
      val total = values.sum()
      DonutSlices(
        colors = slices.map { it.color },
        labels = values.map { value -> label?.takeIf { value / total >= LABEL_THRESHOLD } },
        emphasis = emphasis,
        fadeOthers = selected != null,
      )
    }
  val outerSize = remember(emphasis) { DonutOuter(emphasis) }

  val rotation = rememberPieRotationState()
  val haptics = LocalHapticFeedback.current
  val currentSelected by rememberUpdatedState(selected)
  val currentOnSelect by rememberUpdatedState(onSelect)
  val currentOnDrilldown by rememberUpdatedState(onDrilldown)
  val interactive = selected != null
  val pointerModifier =
    if (!interactive) {
      Modifier
    } else {
      Modifier.pointerInput(slices, values, rotation) {
          val offset = SelectedOffset.toPx()
          detectTapGestures { tap ->
            val index =
              donutSliceAt(tap, size.toSize(), values, rotation.angle, offset)
                ?: return@detectTapGestures
            if (index == currentSelected) {
              currentOnDrilldown?.invoke(slices[index].drilldown)
            } else {
              haptics.performHapticFeedback(SegmentTick)
              currentOnSelect(index)
            }
          }
        }
        .pointerInput(values, rotation) {
          val offset = SelectedOffset.toPx()
          awaitPointerEventScope {
            @Suppress("LoopWithTooManyJumpStatements")
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull() ?: continue
              if (event.type != Move || change.type != Mouse) continue
              val index =
                donutSliceAt(change.position, size.toSize(), values, rotation.angle, offset)
              if (index != null && index != currentSelected) currentOnSelect(index)
            }
          }
        }
    }

  BoxWithConstraints(modifier = modifier.then(pointerModifier), contentAlignment = Center) {
    PieChartHost(
      modifier = Modifier.fillMaxSize(),
      modelProducer = modelProducer,
      rotationState = rotation,
      animationSpec = chartAnimationSpec(),
      chart =
        rememberPieChart(
          sliceProvider = sliceProvider,
          outerSize = outerSize,
          innerSize = DonutHole,
          valueFormatter = PercentFormatter,
        ),
    )

    if (selected != null) {
      val hole = (minOf(maxWidth, maxHeight) - SelectedOffset * 2) * HOLE_FRACTION
      AnimatedContent(
        modifier = Modifier.width(hole * DETAILS_WIDTH_FRACTION),
        targetState = selected,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
      ) { index ->
        slices.getOrNull(index)?.let { slice ->
          SelectedDetails(slice, metric, Percent(values[index], values.sum()))
        }
      }
    }
  }
}

@Composable
private fun SelectedDetails(
  slice: CustomBar,
  metric: CustomMetric,
  percent: Percent,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = CenterHorizontally) {
    Text(
      text = slice.name,
      style = typography.bodySmall,
      color = colors.textSecondary,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = Ellipsis,
    )
    Text(
      text = slice.amount.plotted(metric).formattedText(),
      style = typography.titleMedium,
      color = colors.text,
      maxLines = 1,
    )
    Text(
      text = percent.toString(PERCENT_DECIMALS),
      style = typography.bodySmall,
      color = colors.textTertiary,
    )
  }

// How far each slice is towards being selected, animated as the selection moves
@Composable
private fun rememberEmphasis(
  count: Int,
  selected: Int?,
): List<Animatable<Float, AnimationVector1D>> {
  val emphasis =
    remember(count) { List(count) { index -> Animatable(if (index == selected) 1f else 0f) } }
  LaunchedEffect(emphasis, selected) {
    emphasis.forEachIndexed { index, animatable ->
      launch { animatable.animateTo(if (index == selected) 1f else 0f, EmphasisSpec) }
    }
  }
  return emphasis
}

// Builds each slice from its emphasis when drawn, so animating it only redraws the chart. Slices
// are cached until their emphasis changes
private class DonutSlices(
  private val colors: List<Color>,
  private val labels: List<PieChart.SliceLabel?>,
  private val emphasis: List<Animatable<Float, AnimationVector1D>>,
  private val fadeOthers: Boolean,
) : PieChart.SliceProvider {
  private val cache = arrayOfNulls<Pair<Float, PieChart.Slice>>(colors.size)

  override fun getSlice(
    entry: PieChartModel.Entry,
    index: Int,
    extraStore: ExtraStore,
  ): PieChart.Slice {
    // The model can briefly hold more entries than the slices while new data loads
    val i = index % colors.size
    val amount = emphasis.getOrNull(i)?.value ?: 0f
    cache[i]?.let { (cached, slice) -> if (cached == amount) return slice }
    val alpha = if (fadeOthers) lerp(FADED_ALPHA, 1f, amount) else 1f
    val slice =
      PieChart.Slice(
        fill = Fill(colors[i].copy(alpha = alpha)),
        offsetFromCenter = SelectedOffset * amount,
        label = labels[i],
      )
    cache[i] = amount to slice
    return slice
  }
}

// Vico shrinks the donut by the furthest pushed-out slice. Grow it back by the same amount, so it
// keeps one size while the selection animates
private class DonutOuter(private val emphasis: List<Animatable<Float, AnimationVector1D>>) :
  PieSize.Outer {
  override fun getRadius(
    context: MeasuringContext,
    availableWidth: Float,
    availableHeight: Float,
  ): Float {
    val furthest = emphasis.maxOfOrNull { it.value } ?: 0f
    val offset = with(context) { SelectedOffset.pixels }
    return minOf(availableWidth, availableHeight) / 2 - offset + offset * furthest
  }
}

// The slice under a point on a donut filling [size], or null in the hole or outside it. [offset] is
// how far a selected slice is pushed out, which the donut leaves room for
internal fun donutSliceAt(
  point: Offset,
  size: Size,
  values: List<Double>,
  startAngle: Float,
  offset: Float,
): Int? {
  val center = size.center
  val outer = size.minDimension / 2
  val hole = (outer - offset) * HOLE_FRACTION
  val distance = (point - center).getDistance()
  return if (distance in hole..outer) sliceAt(point, center, values, startAngle) else null
}

// DonutGraph.tsx can't draw negative slices, so leave out anything not above zero once debts are
// flipped positive
internal fun List<CustomBar>.donutSlices(metric: CustomMetric): ImmutableList<CustomBar> {
  val slices = filter { it.amount.plotted(metric) > Zero }
  return slices.toImmutableList()
}

private suspend fun PieChartModelProducer.populateSlices(
  slices: List<CustomBar>,
  metric: CustomMetric,
) = runTransaction {
  if (slices.isNotEmpty()) {
    pieModel { series(slices.map { it.amount.plotted(metric).toDouble() }) }
  }
}

// Upstream's inner radius is about half the outer one
private val DonutHole =
  object : PieSize.Inner {
    override fun getRadius(
      context: MeasuringContext,
      availableWidth: Float,
      availableHeight: Float,
    ): Float = minOf(availableWidth, availableHeight) / 2 * HOLE_FRACTION
  }

private val PercentFormatter = PieValueFormatter { context, value, _ ->
  "${(value / context.model.sum * 100).roundToInt()}%"
}

private val SelectedOffset: Dp = 8.dp
private val EmphasisSpec = spring<Float>(stiffness = StiffnessMediumLow)

private const val HOLE_FRACTION = 0.5f
private const val FADED_ALPHA = 0.45f
private const val PERCENT_DECIMALS = 1

// The widest text that fits inside the hole, as a share of its diameter
private const val DETAILS_WIDTH_FRACTION = 0.8f

// Upstream skips labels on slices under 5% of the donut
private const val LABEL_THRESHOLD = 0.05

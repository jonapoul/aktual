package aktual.budget.reports.components

import aktual.budget.reports.vm.CustomMetric
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.ReceiptLong
import aktual.core.l10n.Strings
import aktual.core.model.Percent
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.fontFamily
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Dimens
import aktual.core.ui.HorizontalSpacer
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.Center
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Alignment.Companion.TopStart
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType.Companion.SegmentTick
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.MeasuringContext
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.pie.PieChart
import com.patrykandpatrick.vico.compose.pie.PieChartHost
import com.patrykandpatrick.vico.compose.pie.PieRotationState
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
 * With a [selected] slice, it grows with a bolder label, the others fade and its details show in
 * the hole. Hovering over another slice passes it to [onSelect]. Tapping one selects it too, and
 * offers to drill down from a menu by the tap.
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
  val modelProducer = remember { PieChartModelProducer() }
  if (isInPreview()) {
    runBlocking { modelProducer.populateSlices(slices, metric) }
  } else {
    LaunchedEffect(slices, metric) { modelProducer.populateSlices(slices, metric) }
  }

  val values =
    remember(slices, metric) {
      slices.map { it.amount.plotted(metric).toDouble() }.toImmutableList()
    }
  val emphasis = rememberEmphasis(slices.size, selected)

  val sliceProvider = rememberDonutSlices(slices, values, emphasis, fadeOthers = selected != null)

  val rotation = rememberPieRotationState()
  val haptics = LocalHapticFeedback.current
  val currentSelected by rememberUpdatedState(selected)
  val currentOnSelect by rememberUpdatedState(onSelect)
  val currentOnDrilldown by rememberUpdatedState(onDrilldown)
  var menu by remember(slices) { mutableStateOf<DonutMenu?>(null) }
  val pointerModifier =
    if (selected == null) {
      Modifier
    } else {
      Modifier.donutGestures(
        values = values,
        rotation = rotation,
        isMenuOpen = { menu != null },
        onHover = { index -> if (index != currentSelected) currentOnSelect(index) },
        onTap = { index, tap ->
          if (index != currentSelected) {
            haptics.performHapticFeedback(SegmentTick)
            currentOnSelect(index)
          }
          if (currentOnDrilldown != null) menu = DonutMenu(index, tap)
        },
      )
    }

  BoxWithConstraints(modifier = modifier.then(pointerModifier), contentAlignment = Center) {
    val sliceColors = slices.map { it.color }
    Canvas(Modifier.fillMaxSize()) {
      drawGrowth(values, sliceColors, emphasis, rotation.angle, fadeOthers = selected != null)
    }

    PieChartHost(
      modifier = Modifier.fillMaxSize(),
      modelProducer = modelProducer,
      rotationState = rotation,
      animationSpec = chartAnimationSpec(),
      chart =
        rememberPieChart(
          sliceProvider = sliceProvider,
          outerSize = DonutOuter,
          innerSize = DonutHole,
          valueFormatter = PercentFormatter,
        ),
    )

    if (selected != null) {
      val hole =
        (minOf(maxWidth, maxHeight) / 2 - SelectedGrowth) * HOLE_FRACTION -
          SelectedGrowth * INWARD_GROWTH
      AnimatedContent(
        modifier = Modifier.width(hole * 2 * DETAILS_WIDTH_FRACTION),
        targetState = selected,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
      ) { index ->
        slices.getOrNull(index)?.let { slice ->
          SelectedDetails(slice, metric, Percent(values[index], values.sum()))
        }
      }
    }

    menu?.let { shown ->
      DrilldownMenu(
        modifier = Modifier.align(TopStart).offset { shown.position.round() },
        slice = slices.getOrNull(shown.index),
        metric = metric,
        percent = Percent(values.getOrElse(shown.index) { 0.0 }, values.sum()),
        onDismiss = { menu = null },
        onDrilldown = { drilldown ->
          menu = null
          onDrilldown?.invoke(drilldown)
        },
      )
    }
  }
}

@Composable
private fun rememberDonutSlices(
  slices: ImmutableList<CustomBar>,
  values: ImmutableList<Double>,
  emphasis: ImmutableList<Animatable<Float, AnimationVector1D>>,
  fadeOthers: Boolean,
): PieChart.SliceProvider {
  val labelColor = colors.reportsInnerLabel
  val label = rememberSliceLabel(labelColor, textSizes.small, Normal)
  val selectedLabel = rememberSliceLabel(labelColor, textSizes.large, Bold)
  val compact = LocalCompactChart.current
  return remember(slices, values, label, selectedLabel, emphasis, fadeOthers, compact) {
    val total = values.sum()
    DonutSlices(
      colors = slices.map { it.color },
      labels =
        values.map { value ->
          if (!compact && value / total >= LABEL_THRESHOLD) label to selectedLabel else null
        },
      emphasis = emphasis,
      fadeOthers = fadeOthers,
    )
  }
}

// Hovering a mouse over a slice passes it to [onHover], unless the menu is open. Tapping one
// passes it to [onTap] with where it was tapped
private fun Modifier.donutGestures(
  values: List<Double>,
  rotation: PieRotationState,
  isMenuOpen: () -> Boolean,
  onHover: (Int) -> Unit,
  onTap: (Int, Offset) -> Unit,
): Modifier =
  pointerInput(values, rotation) {
      val grow = SelectedGrowth.toPx()
      detectTapGestures { tap ->
        donutSliceAt(tap, size.toSize(), values, rotation.angle, grow)?.let { onTap(it, tap) }
      }
    }
    .pointerInput(values, rotation) {
      val grow = SelectedGrowth.toPx()
      awaitPointerEventScope {
        @Suppress("LoopWithTooManyJumpStatements")
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull() ?: continue
          if (event.type != Move || change.type != Mouse || isMenuOpen()) continue
          donutSliceAt(change.position, size.toSize(), values, rotation.angle, grow)?.let(onHover)
        }
      }
    }

// Offers to drill into the tapped slice, under its details
@Composable
private fun DrilldownMenu(
  slice: CustomBar?,
  metric: CustomMetric,
  percent: Percent,
  onDismiss: () -> Unit,
  onDrilldown: OnDrilldown,
  modifier: Modifier = Modifier,
) =
  Box(modifier) {
    AktualDropdownMenu(expanded = true, onDismissRequest = onDismiss) {
      if (slice != null) {
        MenuHeader(
          modifier = Modifier.padding(horizontal = Dimens.Huge, vertical = Dimens.Large),
          slice = slice,
          metric = metric,
          percent = percent,
        )
        HorizontalDivider(color = colors.menuBorder)
      }
      AktualDropdownMenuItem(
        text = Strings.commonViewTransactions,
        leadingIcon = MaterialIcons.ReceiptLong,
        onClick = { slice?.let { onDrilldown(it.drilldown) } ?: onDismiss() },
      )
    }
  }

// The tapped slice's details, above the drilldown menu's options
@Composable
private fun MenuHeader(
  slice: CustomBar,
  metric: CustomMetric,
  percent: Percent,
  modifier: Modifier = Modifier,
) =
  Row(modifier = modifier, verticalAlignment = CenterVertically) {
    LegendDot(slice.color)
    HorizontalSpacer(LegendDotGap)
    Column {
      Text(
        text = slice.name,
        style = typography.bodySmall,
        color = colors.menuItemText,
        maxLines = 2,
        overflow = Ellipsis,
      )
      Row(verticalAlignment = CenterVertically) {
        Text(
          text = slice.amount.plotted(metric).formattedText(),
          style = typography.bodyMedium,
          color = colors.menuItemText,
          fontWeight = Bold,
        )
        HorizontalSpacer(Dimens.Large)
        Text(
          text = percent.toString(PERCENT_DECIMALS),
          style = typography.bodySmall,
          color = colors.textTertiary,
        )
      }
    }
  }

// Where a tap opened the drilldown menu, and the slice it was on
private value class DonutMenu(val index: Int, val position: Offset)

@Composable
private fun rememberSliceLabel(color: Color, size: TextUnit, weight: FontWeight) =
  PieChart.SliceLabel.Inside(
    rememberTextComponent(
      style =
        TextStyle(color = color, fontFamily = fontFamily, fontSize = size, fontWeight = weight),
    ),
  )

// Vico can't size one slice differently, so draw the extra width of each growing slice behind it,
// out past the donut and in towards the hole
private fun DrawScope.drawGrowth(
  values: List<Double>,
  colors: List<Color>,
  emphasis: List<Animatable<Float, AnimationVector1D>>,
  startAngle: Float,
  fadeOthers: Boolean,
) {
  val total = values.sum()
  if (total <= 0.0) return
  val grow = SelectedGrowth.toPx()
  val outer = size.minDimension / 2 - grow
  val hole = outer * HOLE_FRACTION
  var angle = startAngle
  values.forEachIndexed { index, value ->
    val sweep = (value / total * FULL_TURN).toFloat()
    val amount = emphasis.getOrNull(index)?.value ?: 0f
    if (amount > 0f) {
      val color = colors[index].copy(alpha = sliceAlpha(amount, fadeOthers))
      drawRing(color, angle, sweep, from = outer, to = outer + grow * amount)
      drawRing(color, angle, sweep, from = hole - grow * INWARD_GROWTH * amount, to = hole)
    }
    angle += sweep
  }
}

private fun DrawScope.drawRing(color: Color, start: Float, sweep: Float, from: Float, to: Float) {
  val radius = (from + to) / 2
  drawArc(
    color = color,
    startAngle = start,
    sweepAngle = sweep,
    useCenter = false,
    topLeft = center - Offset(radius, radius),
    size = Size(radius * 2, radius * 2),
    style = Stroke(width = to - from),
  )
}

private fun sliceAlpha(emphasis: Float, fadeOthers: Boolean): Float =
  if (fadeOthers) lerp(FADED_ALPHA, 1f, emphasis) else 1f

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
): ImmutableList<Animatable<Float, AnimationVector1D>> {
  val emphasis =
    remember(count) {
      List(count) { index -> Animatable(if (index == selected) 1f else 0f) }.toImmutableList()
    }
  LaunchedEffect(emphasis, selected) {
    emphasis.forEachIndexed { index, animatable ->
      launch { animatable.animateTo(if (index == selected) 1f else 0f, EmphasisSpec) }
    }
  }
  return emphasis
}

// Builds each slice from its emphasis when drawn, so animating it only redraws the chart. Slices
// are cached until their emphasis changes. Each label pair is the usual one and the selected one
private class DonutSlices(
  private val colors: List<Color>,
  private val labels: List<Pair<PieChart.SliceLabel, PieChart.SliceLabel>?>,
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
    cache[i]?.let { [cached, slice] -> if (cached == amount) return slice }
    val slice =
      PieChart.Slice(
        fill = Fill(colors[i].copy(alpha = sliceAlpha(amount, fadeOthers))),
        label = labels[i]?.let { [usual, bold] -> if (amount > HALF) bold else usual },
      )
    cache[i] = amount to slice
    return slice
  }
}

// Leaves room around the donut for a selected slice to grow into
private val DonutOuter =
  object : PieSize.Outer {
    override fun getRadius(
      context: MeasuringContext,
      availableWidth: Float,
      availableHeight: Float,
    ): Float = minOf(availableWidth, availableHeight) / 2 - with(context) { SelectedGrowth.pixels }
  }

// The slice under a point on a donut filling [size], or null in the hole or outside it. [grow] is
// how far a selected slice grows out, which the donut leaves room for
internal fun donutSliceAt(
  point: Offset,
  size: Size,
  values: List<Double>,
  startAngle: Float,
  grow: Float,
): Int? {
  val center = size.center
  val outer = size.minDimension / 2
  val hole = (outer - grow) * HOLE_FRACTION - grow * INWARD_GROWTH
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

private val SelectedGrowth: Dp = 8.dp
private val EmphasisSpec = spring<Float>(stiffness = StiffnessMediumLow)

private const val HOLE_FRACTION = 0.5f
private const val FADED_ALPHA = 0.45f
private const val PERCENT_DECIMALS = 1
private const val FULL_TURN = 360.0
private const val HALF = 0.5f

// How far a selected slice grows in towards the hole, as a share of how far it grows out
private const val INWARD_GROWTH = 0.5f

// The widest text that fits inside the hole, as a share of its diameter
private const val DETAILS_WIDTH_FRACTION = 0.8f

// Upstream skips labels on slices under 5% of the donut
private const val LABEL_THRESHOLD = 0.05

package aktual.budget.reports.components

import aktual.budget.model.Amount
import aktual.budget.model.BalanceType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.CustomReportMode
import aktual.budget.model.GraphType
import aktual.budget.model.GroupBy
import aktual.budget.reports.vm.CustomData
import aktual.budget.reports.vm.CustomDrilldown
import aktual.budget.reports.vm.CustomGroup
import aktual.budget.reports.vm.CustomGroupIntervalTotals
import aktual.budget.reports.vm.CustomGroupTotals
import aktual.budget.reports.vm.CustomInterval
import aktual.budget.reports.vm.CustomIntervalTotals
import aktual.budget.reports.vm.CustomMetric
import aktual.budget.reports.vm.CustomReportConfig
import aktual.budget.reports.vm.CustomReportDates
import aktual.budget.reports.vm.CustomTotals
import aktual.budget.reports.vm.CustomTrend
import aktual.budget.reports.vm.canDrillDown
import aktual.budget.reports.vm.metric
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.CardShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.formattedText
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import kotlinx.datetime.yearMonth

@Composable
@Suppress("CyclomaticComplexMethod")
internal fun CustomChart(
  data: CustomData,
  modifier: Modifier = Modifier,
  includeHeader: Boolean = true,
  onDrilldown: OnDrilldown? = null,
) =
  Column(modifier = modifier) {
    val compact = LocalCompactChart.current
    if (includeHeader) {
      if (compact) {
        CompactHeader(modifier = Modifier.padding(Dimens.Medium).fillMaxWidth(), data = data)
      } else {
        RegularHeader(modifier = Modifier.padding(Dimens.Medium).fillMaxWidth(), data = data)
      }
    }

    val graphType = data.config.graphType
    val metric = data.config.balanceType.metric
    val bars = customBars(data).let { if (graphType == DonutGraph) it.donutSlices(metric) else it }
    val chartModifier = Modifier.fillMaxWidth().weight(1f)
    // As upstream, cards on the dashboard and the editor's preview don't drill down
    val drilldown = onDrilldown?.takeIf { !compact && data.canDrillDown }
    // A full-size donut starts with its first slice selected, as upstream does
    val selectable = graphType == DonutGraph && !compact && bars.isNotEmpty()
    var selected by remember(bars, selectable) { mutableStateOf(if (selectable) 0 else null) }
    when {
      !data.config.isSupported() ->
        Message(Strings.reportsCustomGraphUnsupported, colors.warningText, chartModifier)

      bars.isEmpty() || data.intervals.isEmpty() ->
        Message(Strings.reportsCustomEmpty, colors.textTertiary, chartModifier)

      graphType == BarGraph -> CustomBarChart(data, bars, chartModifier, drilldown)

      graphType == StackedBarGraph -> CustomStackedBarChart(data, bars, chartModifier, drilldown)

      graphType == LineGraph -> CustomLineChart(data, bars, chartModifier, drilldown)

      graphType == AreaGraph -> CustomAreaChart(data, chartModifier, drilldown)

      graphType == TableGraph -> CustomTable(data, chartModifier, drilldown)

      graphType == DonutGraph ->
        CustomDonutChart(
          slices = bars,
          metric = metric,
          modifier = chartModifier,
          selected = selected,
          onSelect = { selected = it },
          onDrilldown = drilldown,
        )

      else -> CustomBarLineChart(data, chartModifier, drilldown)
    }

    if (!compact && data.config.hasLegend() && bars.isNotEmpty()) {
      Legend(
        modifier = Modifier.padding(top = Dimens.Large).fillMaxWidth(),
        bars = bars,
        selected = selected,
        onSelect = { selected = it },
      )
    }
  }

// Stacked bars and lines draw a series per group, so they can't be grouped by interval. Area and
// bar-line charts always draw the intervals. A table's interval columns can't hold interval rows
internal fun CustomReportConfig.isSupported(): Boolean =
  when (graphType) {
    BarGraph,
    AreaGraph,
    BarLineGraph,
    DonutGraph -> true
    StackedBarGraph,
    LineGraph -> groupBy != Interval
    TableGraph -> mode != Time || groupBy != Interval
    Unknown -> false
  }

// ReportOptions disableLegend: area charts have nothing to name, intervals are named on the axis
// (except on a donut, which has none) and tables name their own rows
private fun CustomReportConfig.hasLegend(): Boolean =
  (groupBy != Interval || graphType == DonutGraph) &&
    graphType != AreaGraph &&
    graphType != BarLineGraph &&
    graphType != TableGraph

@Composable
private fun Message(text: String, color: Color, modifier: Modifier = Modifier) =
  Box(modifier = modifier, contentAlignment = Center) {
    Text(text = text, style = typography.titleLarge, color = color, textAlign = Center)
  }

@Composable
private fun CompactHeader(
  data: CustomData,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier.fillMaxWidth()) {
    Text(text = data.title, overflow = Ellipsis)
    DateRangeText(dateRange(data.config.dates))
  }

@Composable
private fun RegularHeader(
  data: CustomData,
  modifier: Modifier = Modifier,
) =
  Row(modifier = modifier, verticalAlignment = CenterVertically) {
    DateRangeText(
      modifier = Modifier.weight(1f),
      text = dateRange(data.config.dates),
      color = colors.text,
    )

    Text(
      text = data.totals[data.config.balanceType.metric].formattedText(),
      style = typography.bodyLarge,
    )
  }

/**
 * One bar of a bar chart, or one legend entry of a stacked bar chart, and what it drills down to
 */
@Immutable
internal data class CustomBar(
  val name: String,
  val amount: Amount,
  val color: Color,
  val drilldown: CustomDrilldown = CustomDrilldown(),
)

// packages/desktop-client/src/components/reports/ReportLegend.tsx. With a [selected] bar, the
// entries pick it and the others fade
@Composable
private fun Legend(
  bars: ImmutableList<CustomBar>,
  modifier: Modifier = Modifier,
  selected: Int? = null,
  onSelect: (Int) -> Unit = {},
) =
  AnimatedFlowRow(modifier = modifier.heightIn(max = LegendMaxHeight).verticalScrollWithBar()) {
    bars.fastForEachIndexed { index, bar ->
      item(key = bar.name) {
        if (selected == null) {
          LegendItem(bar.name, bar.color)
        } else {
          val isSelected = index == selected
          val alpha by animateFloatAsState(if (isSelected) 1f else LEGEND_FADED_ALPHA)
          LegendItem(
            modifier =
              Modifier.clip(CardShape)
                .selectable(selected = isSelected, role = Tab, onClick = { onSelect(index) })
                .graphicsLayer { this.alpha = alpha }
                .padding(horizontal = Dimens.Medium, vertical = Dimens.Small),
            text = bar.name,
            color = bar.color,
          )
        }
      }
    }
  }

private const val LEGEND_FADED_ALPHA = 0.5f

private val LegendMaxHeight = 96.dp

@Composable
private fun dateRange(dates: CustomReportDates): String =
  when (dates) {
    is Live -> dates.type.string()
    is Static -> dateRange(dates.start.yearMonth, dates.end.yearMonth)
  }

@Preview
@Composable
private fun PreviewCustomChart(
  @PreviewParameter(CustomChartProvider::class) params: ColorParams<CustomChartParams>,
) =
  PreviewWithColorParams(params, isPrivacyEnabled = params.data.isPrivacyEnabled) {
    CompositionLocalProvider(LocalCompactChart provides compact) {
      CustomChart(
        modifier =
          Modifier.background(colors.background, CardShape)
            .width(WIDTH.dp)
            .height(if (compact) 300.dp else 500.dp)
            .padding(5.dp),
        data = data,
      )
    }
  }

private value class CustomChartParams(
  val data: CustomData,
  val compact: Boolean,
  val isPrivacyEnabled: Boolean = false,
)

private class CustomChartProvider :
  ColorParamsProvider<CustomChartParams>(
    "Default" to CustomChartParams(PREVIEW_CUSTOM_DATA, compact = false),
    "Private" to CustomChartParams(PREVIEW_CUSTOM_DATA, compact = false, isPrivacyEnabled = true),
    "Compact" to CustomChartParams(PREVIEW_CUSTOM_DATA, compact = true),
    "Bar" to CustomChartParams(previewCustomData(BarGraph, Interval, Net), compact = false),
    "Bar compact" to CustomChartParams(previewCustomData(BarGraph, Interval, Net), compact = true),
    "Stacked bar" to
      CustomChartParams(previewCustomData(StackedBarGraph, Category, Payment), compact = false),
    "Stacked bar compact" to
      CustomChartParams(previewCustomData(StackedBarGraph, Category, Payment), compact = true),
    "Stacked bar net" to
      CustomChartParams(previewCustomData(StackedBarGraph, Category, Net), compact = false),
    "Line" to CustomChartParams(previewCustomData(LineGraph, Category, Payment), compact = false),
    "Line compact" to
      CustomChartParams(previewCustomData(LineGraph, Category, Payment), compact = true),
    "Line trend" to
      CustomChartParams(
        previewCustomData(LineGraph, Category, Payment, showTrendLines = true),
        compact = false,
      ),
    "Area net" to CustomChartParams(previewCustomData(AreaGraph, Interval, Net), compact = false),
    "Area compact" to
      CustomChartParams(previewCustomData(AreaGraph, Interval, Payment), compact = true),
    "Bar line" to
      CustomChartParams(previewCustomData(BarLineGraph, Interval, Net), compact = false),
    "Donut" to CustomChartParams(previewCustomData(DonutGraph, Category, Payment), compact = false),
    "Donut compact" to
      CustomChartParams(previewCustomData(DonutGraph, Category, Payment), compact = true),
    "Donut interval" to
      CustomChartParams(previewCustomData(DonutGraph, Interval, Payment), compact = false),
    "Table" to CustomChartParams(previewCustomData(TableGraph, Category, Payment), compact = false),
    "Table compact" to
      CustomChartParams(previewCustomData(TableGraph, Category, Payment), compact = true),
    "Table payee" to CustomChartParams(previewCustomData(TableGraph, Payee, Net), compact = false),
    "Table interval" to
      CustomChartParams(previewCustomData(TableGraph, Interval, Net), compact = false),
    "Table time" to
      CustomChartParams(
        previewCustomData(TableGraph, Category, Payment, mode = Time),
        compact = false,
      ),
    "Table time compact" to
      CustomChartParams(
        previewCustomData(TableGraph, Category, Payment, mode = Time),
        compact = true,
      ),
  )

private val PREVIEW_START = LocalDate(2025, Month.JANUARY, 1)
private val PREVIEW_END = LocalDate(2025, Month.JUNE, 30)

// Monthly assets and debts per category, January to June 2025
private val PREVIEW_AMOUNTS =
  listOf(
    "Salary" to listOf(3200 to 0, 3200 to 0, 3300 to 0, 3300 to 0, 3300 to 0, 3500 to 0),
    "Groceries" to listOf(0 to -420, 0 to -380, 0 to -455, 0 to -410, 15 to -390, 0 to -470),
    "Rent" to listOf(0 to -1200, 0 to -1200, 0 to -1200, 0 to -1200, 0 to -1200, 0 to -1250),
    "Eating out" to listOf(0 to -130, 0 to -85, 0 to -210, 0 to -60, 0 to -145, 0 to -190),
    "Transport" to listOf(0 to -90, 0 to -95, 0 to -110, 0 to -90, 0 to -80, 0 to -120),
    "Holiday" to listOf(0 to 0, 0 to 0, 0 to -650, 0 to 0, 0 to 0, 0 to -2400),
  )

val PREVIEW_CUSTOM_DATA = previewCustomData(BarGraph, Category, Payment)

internal fun previewCustomData(
  graphType: GraphType,
  groupBy: GroupBy,
  balanceType: BalanceType,
  showTrendLines: Boolean = false,
  mode: CustomReportMode =
    if (graphType == StackedBarGraph || graphType == LineGraph) Time else Total,
): CustomData {
  val metric = balanceType.metric
  val intervals =
    (PREVIEW_START.month.number..PREVIEW_END.month.number).map { month ->
      val yearMonth = YearMonth(PREVIEW_START.year, month)
      CustomInterval(start = yearMonth.firstDay, range = yearMonth.firstDay..yearMonth.lastDay)
    }

  val groups =
    PREVIEW_AMOUNTS.asSequence()
      .mapIndexed { index, [name, amounts] ->
        val totals = amounts.map { [assets, debts] -> previewTotals(assets, debts) }
        CustomGroupTotals(
          group = CustomGroup.Category(CategoryId("category-$index"), name),
          totals = totals.reduce(::plus),
          intervals =
            intervals
              .zip(totals) { interval, t -> CustomGroupIntervalTotals(interval, t, Zero) }
              .toImmutableList(),
          categories = persistentListOf(),
        )
      }
      .filter { it.totals[metric] != Zero }
      .sortedByDescending { it.totals[metric].plotted(metric) }
      .toList()

  val intervalTotals = intervals.mapIndexed { index, interval ->
    CustomIntervalTotals(
      interval = interval,
      totals = groups.map { it.intervals[index].totals }.reduce(::plus),
      stacked =
        groups
          .associate { it.group to it.intervals[index].totals.stacked(metric) }
          .toImmutableMap(),
    )
  }

  return CustomData(
    title = "My Custom Report",
    config =
      CustomReportConfig(
        mode = mode,
        groupBy = groupBy,
        balanceType = balanceType,
        graphType = graphType,
        interval = Monthly,
        dates = CustomReportDates.Static(start = PREVIEW_START, end = PREVIEW_END),
        showEmpty = false,
        showOffBudget = false,
        showHidden = false,
        showUncategorized = false,
        selectedCategories = persistentListOf(),
        conditions = persistentListOf(),
        conditionsOp = And,
        sortBy = Desc,
        trimIntervals = false,
        showTrendLines = showTrendLines,
        colorScheme = null,
      ),
    range = PREVIEW_START..PREVIEW_END,
    intervals = intervalTotals.toImmutableList(),
    intervalCount = intervalTotals.size,
    groups = groups.toImmutableList(),
    categoryGroups = previewCategoryGroups(groups, intervals),
    totals = groups.map { it.totals }.reduce(::plus),
    // Not a real fit, just something to draw
    trends =
      if (showTrendLines) {
        groups
          .associate { group ->
            val stacked = intervalTotals.map { it.stacked[group.group] ?: Zero }
            group.group to CustomTrend(stacked.first(), stacked.average())
          }
          .toImmutableMap()
      } else {
        persistentMapOf()
      },
  )
}

// Salary under income, everything else under expenses
private fun previewCategoryGroups(
  categories: List<CustomGroupTotals>,
  intervals: List<CustomInterval>,
): ImmutableList<CustomGroupTotals> =
  categories
    .groupBy { (it.group as Category).name == "Salary" }
    .map { [isIncome, children] ->
      val name = if (isIncome) "Income" else "Expenses"
      CustomGroupTotals(
        group = CustomGroup.Group(CategoryGroupId(name), name),
        totals = children.map { it.totals }.reduce(::plus),
        intervals =
          intervals
            .mapIndexed { index, interval ->
              val totals = children.map { it.intervals[index].totals }.reduce(::plus)
              CustomGroupIntervalTotals(interval, totals, Zero)
            }
            .toImmutableList(),
        categories = children.toImmutableList(),
      )
    }
    .toImmutableList()

private fun previewTotals(assets: Int, debts: Int): CustomTotals {
  val net = assets + debts
  return CustomTotals(
    assets = Amount(assets.toDouble()),
    debts = Amount(debts.toDouble()),
    netAssets = Amount(net.coerceAtLeast(0).toDouble()),
    netDebts = Amount(net.coerceAtMost(0).toDouble()),
    total = Amount(net.toDouble()),
  )
}

private fun List<Amount>.average(): Amount = Amount(sumOf { it.toDouble() } / size)

private fun plus(a: CustomTotals, b: CustomTotals) =
  CustomTotals(
    assets = a.assets + b.assets,
    debts = a.debts + b.debts,
    netAssets = a.netAssets + b.netAssets,
    netDebts = a.netDebts + b.netDebts,
    total = a.total + b.total,
  )

private fun CustomTotals.stacked(metric: CustomMetric): Amount =
  when (metric) {
    Debts -> -debts
    NetDebts -> -netDebts
    Assets,
    NetAssets,
    Total -> this[metric]
  }

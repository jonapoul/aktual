package aktual.budget.reports.vm

import aktual.budget.model.BalanceType
import aktual.budget.model.CustomReportMode
import aktual.budget.model.DateRangeType
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.GraphType
import aktual.budget.model.GroupBy
import aktual.budget.model.Interval
import aktual.budget.model.SortBy
import aktual.budget.model.TagId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import kotlinx.datetime.YearMonthRange
import kotlinx.datetime.yearMonth

// packages/desktop-client/src/components/reports/ReportOptions.ts and disabledList.ts. Category and
// group is only for donut graphs, which aren't drawn yet, so neither is offered

val CUSTOM_MODES = persistentListOf<CustomReportMode>(Total, Time)

val CUSTOM_GROUP_BYS =
  persistentListOf<GroupBy>(
    Category,
    Group,
    Payee,
    Account,
    GroupBy.Interval,
    Tag,
  )

val CUSTOM_BALANCE_TYPES =
  persistentListOf<BalanceType>(
    Payment,
    Deposit,
    Net,
    NetPayment,
    NetDeposit,
    Budgeted,
  )

val CUSTOM_SORT_BYS = persistentListOf<SortBy>(Asc, Desc, Name, Budget)

val CUSTOM_INTERVALS = Interval.known

// ReportTopbar.tsx: the bar button draws stacked bars in time mode
val CustomReportConfig.graphOptions: ImmutableList<GraphType>
  get() = persistentListOf(TableGraph, barGraph(mode), LineGraph, AreaGraph)

fun CustomReportConfig.isGraphEnabled(graph: GraphType): Boolean = graph !in disabledGraphs(mode)

fun CustomReportConfig.isGroupByEnabled(option: GroupBy): Boolean {
  val budgetedOnly = balanceType == Budgeted && option in NOT_BUDGETED_GROUP_BYS
  return !budgetedOnly && option !in rules().disabledGroupBys
}

// CustomReport.tsx disabledItems('type'): bar graphs of intervals allow every type
fun CustomReportConfig.isBalanceTypeEnabled(option: BalanceType): Boolean =
  graphType == BarGraph && groupBy == GroupBy.Interval || option !in rules().disabledBalanceTypes

fun CustomReportConfig.isIntervalEnabled(option: Interval): Boolean =
  balanceType != Budgeted || option != Daily && option != Weekly

// ReportSidebar.tsx disableSort
val CustomReportConfig.showsSort: Boolean
  get() = graphType == TableGraph || groupBy != GroupBy.Interval && !rules().disableSort

// Only ranges ending in the past can be stretched to include the current period
val CustomReportConfig.canIncludeCurrent: Boolean
  get() = (dates as? Live)?.type in INCLUDE_CURRENT_RANGES

val CustomReportConfig.canShowTrendLines: Boolean
  get() = graphType == LineGraph

fun dateRangeOptions(interval: Interval): ImmutableList<DateRangeType> =
  DateRangeType.known.filter { interval in it.intervals() }.toImmutableList()

// ReportSidebar.tsx onChangeMode() then CustomReport.tsx defaultModeItems()
fun CustomReportConfig.withMode(mode: CustomReportMode): CustomReportConfig {
  val swapped =
    when (graphType) {
      BarGraph,
      StackedBarGraph -> barGraph(mode)
      AreaGraph,
      BarLineGraph,
      DonutGraph,
      LineGraph,
      TableGraph,
      Unknown -> graphType
    }
  val graph = if (swapped in disabledGraphs(mode)) TableGraph else swapped
  return copy(mode = mode, graphType = graph).withAllowedGroupBy().withAllowedBalanceType()
}

// ReportTopbar.tsx onChangeGraph() then CustomReport.tsx defaultItems()
fun CustomReportConfig.withGraphType(graph: GraphType): CustomReportConfig =
  copy(graphType = graph).withAllowedGroupBy().withAllowedBalanceType().withDefaultSort()

// ReportSidebar.tsx onChangeSplit()
fun CustomReportConfig.withGroupBy(option: GroupBy): CustomReportConfig =
  copy(groupBy = option).withAllowedBalanceType().withDefaultSort()

// ReportSidebar.tsx onChangeBalanceType(): budgets have no payee, account or tag, and are monthly
fun CustomReportConfig.withBalanceType(option: BalanceType): CustomReportConfig {
  var config = copy(balanceType = option)
  if (option == Budgeted) {
    if (groupBy in NOT_BUDGETED_GROUP_BYS) config = config.withGroupBy(Category)
    if (interval == Daily || interval == Weekly) config = config.withIntervalRange(Monthly)
  }
  return config
}

// A live range the interval doesn't offer moves to the interval's default, and a static one widens
// to whole quarters or weeks for quarterly or weekly reports
fun CustomReportConfig.withInterval(
  option: Interval,
  firstDayOfWeek: FirstDayOfWeek,
): CustomReportConfig {
  val config = withIntervalRange(option)
  val static = config.dates as? Static ?: return config
  return when (option) {
    Quarterly ->
      config.withStaticMonths(static.start.yearMonth, static.end.yearMonth, firstDayOfWeek)
    Weekly -> config.copy(dates = static.toWholeWeeks(firstDayOfWeek))
    Daily,
    Monthly,
    Yearly,
    Unknown -> config
  }
}

// TagScopeSelector.tsx applyScope(): the picked tags in the order they're listed. None, or every
// one, covers all tags
fun CustomReportConfig.withTagScope(
  selected: Set<TagId>,
  visible: List<TagId>,
): CustomReportConfig {
  val ids = visible.filter { it in selected }
  val scope =
    if (ids.isEmpty() || ids.size == visible.size) {
      CustomTagScope.All
    } else {
      CustomTagScope.Selected(ids.toImmutableList())
    }
  return copy(tagScope = scope)
}

fun CustomReportConfig.withDateRange(type: DateRangeType): CustomReportConfig {
  val includeCurrent = (dates as? Live)?.includeCurrent != false
  return copy(dates = CustomReportDates.Live(type, includeCurrent))
}

fun CustomReportConfig.withIncludeCurrent(includeCurrent: Boolean): CustomReportConfig {
  val live = dates as? Live ?: return this
  return copy(dates = live.copy(includeCurrent = includeCurrent))
}

// The static range starts as whatever the live range covers now, whole months either side
fun CustomReportConfig.withStaticDates(
  current: LocalDateRange,
  firstDayOfWeek: FirstDayOfWeek,
): CustomReportConfig =
  withStaticMonths(current.start.yearMonth, current.endInclusive.yearMonth, firstDayOfWeek)

fun CustomReportConfig.withLiveDates(): CustomReportConfig =
  copy(dates = CustomReportDates.Live(defaultRange(interval), includeCurrent = true))

// Moving one end past the other moves both. Quarterly and weekly reports cover whole quarters or
// weeks, as upstream's pickers only offer those
fun CustomReportConfig.withStaticMonths(
  start: YearMonth,
  end: YearMonth,
  firstDayOfWeek: FirstDayOfWeek,
): CustomReportConfig {
  val last = maxOf(start, end)
  val months = CustomReportDates.Static(start.firstDay, last.lastDay)
  val dates =
    when (interval) {
      Quarterly ->
        CustomReportDates.Static(quarter(start).start.firstDay, quarter(last).endInclusive.lastDay)
      Weekly -> months.toWholeWeeks(firstDayOfWeek)
      Daily,
      Monthly,
      Yearly,
      Unknown -> months
    }
  return copy(dates = dates)
}

// The months the pickers show. A weekly range can reach into the months either side, so each end
// shows the month its week was widened from, or every edit would move the range a month further out
fun CustomReportConfig.staticMonths(firstDayOfWeek: FirstDayOfWeek): YearMonthRange? {
  val static = dates as? Static ?: return null
  return if (interval == Weekly) {
    val start = weekEnd(static.start, firstDayOfWeek)
    val end = weekStart(static.end, firstDayOfWeek)
    YearMonthRange(start.yearMonth, maxOf(start, end).yearMonth)
  } else {
    YearMonthRange(static.start.yearMonth, static.end.yearMonth)
  }
}

private fun CustomReportConfig.withIntervalRange(option: Interval): CustomReportConfig {
  val live = dates as? Live
  val newDates =
    if (live != null && live.type !in dateRangeOptions(option)) {
      live.copy(type = defaultRange(option))
    } else {
      dates
    }
  return copy(interval = option, dates = newDates)
}

private fun CustomReportDates.Static.toWholeWeeks(firstDayOfWeek: FirstDayOfWeek) =
  CustomReportDates.Static(weekStart(start, firstDayOfWeek), weekEnd(end, firstDayOfWeek))

private value class GraphRules(
  val disabledGroupBys: Set<GroupBy>,
  val defaultGroupBy: GroupBy,
  val disabledBalanceTypes: Set<BalanceType>,
  val defaultSort: SortBy,
  val disableSort: Boolean,
)

private fun CustomReportConfig.rules(): GraphRules =
  when (mode) {
    Time -> timeRules(graphType)
    Total,
    Unknown -> totalRules(graphType)
  }

private fun totalRules(graph: GraphType): GraphRules =
  when (graph) {
    TableGraph -> GraphRules(setOf(CategoryGroup), Category, emptySet(), Budget, false)
    AreaGraph ->
      GraphRules(
        disabledGroupBys = GroupBy.entries.toSet() - GroupBy.Interval,
        defaultGroupBy = GroupBy.Interval,
        disabledBalanceTypes = emptySet(),
        defaultSort = Desc,
        disableSort = true,
      )
    DonutGraph -> GraphRules(emptySet(), Category, setOf(Net), Desc, false)
    BarGraph,
    BarLineGraph,
    LineGraph,
    StackedBarGraph,
    Unknown -> GraphRules(setOf(CategoryGroup), Category, emptySet(), Desc, false)
  }

private fun timeRules(graph: GraphType): GraphRules {
  val disabledGroupBys = setOf(GroupBy.Interval, CategoryGroup)
  val disabledBalanceTypes =
    if (graph == TableGraph) setOf<BalanceType>(NetPayment, NetDeposit) else emptySet()
  return GraphRules(disabledGroupBys, Category, disabledBalanceTypes, Desc, true)
}

private fun CustomReportConfig.withAllowedGroupBy(): CustomReportConfig {
  val rules = rules()
  return if (groupBy in rules.disabledGroupBys) copy(groupBy = rules.defaultGroupBy) else this
}

private fun CustomReportConfig.withAllowedBalanceType(): CustomReportConfig =
  if (isBalanceTypeEnabled(balanceType)) this else copy(balanceType = Payment)

private fun CustomReportConfig.withDefaultSort(): CustomReportConfig =
  copy(sortBy = rules().defaultSort)

private fun barGraph(mode: CustomReportMode): GraphType =
  if (mode == Time) StackedBarGraph else BarGraph

// disabledList.ts modeOptions disabledGraph. Total mode can't draw a stacked bar either, since the
// bar button means a plain bar there
private fun disabledGraphs(mode: CustomReportMode): Set<GraphType> =
  when (mode) {
    Time -> setOf(AreaGraph, DonutGraph, BarGraph)
    Total,
    Unknown -> setOf(LineGraph, StackedBarGraph)
  }

// disabledList.ts intervalOptions defaultRange
private fun defaultRange(interval: Interval): DateRangeType =
  when (interval) {
    Daily -> ThisMonth
    Weekly -> Last3Months
    Quarterly -> Last12Months
    Yearly -> YearToDate
    Monthly,
    Unknown -> Last6Months
  }

// ReportOptions.ts dateRangeOptions: which intervals each range is offered for
@Suppress("CyclomaticComplexMethod")
private fun DateRangeType.intervals(): Set<Interval> =
  when (this) {
    ThisWeek,
    LastWeek -> setOf(Daily, Weekly)
    ThisMonth,
    LastMonth,
    Last30Days,
    Last3Months -> setOf(Daily, Weekly, Monthly)
    CurrentQuarter,
    PreviousQuarter -> setOf(Daily, Weekly, Monthly, Quarterly)
    Last6Months,
    Last12Months -> setOf(Monthly, Quarterly)
    YearToDate,
    LastYear,
    PriorYearToDate,
    AllTime -> setOf(Weekly, Monthly, Quarterly, Yearly)
    Unknown -> emptySet()
  }

private val NOT_BUDGETED_GROUP_BYS = setOf<GroupBy>(Payee, Account, Tag)

// disabledList.ts currentIntervalOptions lists the ranges that can't include the current period
private val INCLUDE_CURRENT_RANGES =
  setOf<DateRangeType>(
    LastWeek,
    Last3Months,
    Last6Months,
    Last12Months,
  )

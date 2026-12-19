package aktual.budget.reports.components

import aktual.budget.model.Amount
import aktual.budget.reports.vm.CalendarData
import aktual.budget.reports.vm.CalendarDay
import aktual.budget.reports.vm.CalendarMonth
import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowThickDown
import aktual.core.icons.ArrowThickUp
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.fontFamily
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.CardShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HorizontalSpacer
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.formattedText
import aktual.core.ui.scrollbar
import aktual.core.ui.stringLong
import aktual.core.ui.stringShort
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize.Max
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.onDay

@Composable
internal fun CalendarChart(
  data: CalendarData,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
  includeHeader: Boolean = true,
) =
  if (LocalCompactChart.current) {
    CompactCalendarChart(data, onAction, modifier, includeHeader)
  } else {
    RegularCalendarChart(data, onAction, modifier, includeHeader)
  }

@Composable
private fun CompactCalendarChart(
  data: CalendarData,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
  includeHeader: Boolean = true,
) =
  Column(modifier = modifier) {
    if (includeHeader) {
      CalendarSummary(modifier = Modifier.padding(Dimens.VeryLarge), data = data)
    }

    val listState = rememberLazyListState()
    LazyRow(
      modifier = Modifier.scrollbar(listState),
      horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
      state = listState,
    ) {
      items(items = data.months, key = { it.month.toString() }) { month ->
        CalendarMonth(
          modifier =
            if (data.months.size == 1) Modifier.fillParentMaxWidth() else Modifier.width(500.dp),
          month = month,
          firstDayOfWeek = data.firstDayOfWeek,
          onClickDay = { date -> onAction(ChartAction.ClickCalendarDay(data, date)) },
        )
      }
    }
  }

@Composable
private fun RegularCalendarChart(
  data: CalendarData,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
  includeHeader: Boolean = true,
) =
  Column(modifier = modifier) {
    if (includeHeader) {
      CalendarSummary(
        modifier = Modifier.padding(Dimens.VeryLarge).fillMaxWidth().wrapContentHeight(),
        data = data,
      )
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
      items(items = data.months, key = { it.month.toString() }) { month ->
        CalendarMonth(
          modifier = Modifier.animateItem(),
          month = month,
          firstDayOfWeek = data.firstDayOfWeek,
          onClickDay = { date -> onAction(ChartAction.ClickCalendarDay(data, date)) },
        )
      }
    }
  }

@Composable
internal fun MonthHeader(
  month: CalendarMonth,
  modifier: Modifier = Modifier,
) =
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.End,
  ) {
    val compact = LocalCompactChart.current
    Text(
      modifier = Modifier.weight(1f),
      text = month.month.stringLong(),
      fontWeight = Bold,
      color = colors.textTertiary,
    )

    if (compact) {
      Income(modifier = Modifier.wrapContentWidth(), month = month)

      HorizontalSpacer(Dimens.Medium)

      Expenses(modifier = Modifier.wrapContentWidth(), month = month)
    } else {
      Column(
        modifier = Modifier.width(Max),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
      ) {
        Income(modifier = Modifier.fillMaxWidth(), month = month)
        Expenses(modifier = Modifier.fillMaxWidth(), month = month)
      }
    }
  }

@Composable
private fun Income(
  month: CalendarMonth,
  modifier: Modifier = Modifier,
) =
  Row(modifier = modifier, verticalAlignment = CenterVertically) {
    val compact = LocalCompactChart.current
    Icon(
      modifier = Modifier.size(iconSize(compact)),
      imageVector = AktualIcons.ArrowThickUp,
      tint = colors.reportsBlue,
      contentDescription = null,
    )
    Text(
      modifier = if (compact) Modifier else Modifier.weight(1f),
      text = month.income.formattedText(),
      color = colors.reportsBlue,
      textAlign = End,
    )
  }

@Composable
private fun Expenses(
  month: CalendarMonth,
  modifier: Modifier = Modifier,
) =
  Row(modifier = modifier, verticalAlignment = CenterVertically) {
    val compact = LocalCompactChart.current
    Icon(
      modifier = Modifier.size(iconSize(compact)),
      imageVector = AktualIcons.ArrowThickDown,
      tint = colors.reportsRed,
      contentDescription = null,
    )
    Text(
      modifier = if (compact) Modifier else Modifier.weight(1f),
      text = month.expenses.formattedText(),
      color = colors.reportsRed,
      textAlign = End,
    )
  }

private fun iconSize(compact: Boolean) = if (compact) 12.dp else 16.dp

@Composable
internal fun CalendarSummary(
  data: CalendarData,
  modifier: Modifier = Modifier,
): Unit =
  Column(modifier = modifier.fillMaxWidth()) {
    val compact = LocalCompactChart.current
    Row(modifier = Modifier.fillMaxWidth()) {
      Text(
        modifier = Modifier.weight(1f),
        text = data.title,
        overflow = Ellipsis,
      )

      DateRangeText(dateRange(data.start, data.end))
    }

    if (compact) return

    Row {
      Text(
        modifier = Modifier.weight(1f),
        text = Strings.reportsCalendarIncome,
        textAlign = End,
      )
      Text(
        modifier = Modifier.weight(1f),
        text = data.income.formattedText(),
        color = colors.reportsBlue,
        textAlign = End,
      )
    }

    Row {
      Text(
        modifier = Modifier.weight(1f),
        text = Strings.reportsCalendarExpenses,
        textAlign = End,
      )
      Text(
        modifier = Modifier.weight(1f),
        text = data.expenses.formattedText(),
        color = colors.reportsRed,
        textAlign = End,
      )
    }
  }

@Composable
internal fun DayButton(
  day: CalendarDay,
  month: CalendarMonth,
  onClick: (LocalDate) -> Unit,
  textStyle: TextStyle,
  modifier: Modifier = Modifier,
) {
  // Padding days still take up a cell, keeping the other days in their weekday column
  if (!day.isValid) {
    Spacer(modifier)
    return
  }

  val compact = LocalCompactChart.current
  Box(
    modifier =
      modifier
        .background(color = colors.calendarCellBackground, shape = CardShape)
        // Compact charts sit in report cards, which handle clicks themselves. A disabled clickable
        // would still consume the tap, so leave it off entirely
        .then(
          if (compact) Modifier else Modifier.clickable { onClick(month.month.onDay(day.day)) },
        ),
    contentAlignment = Center,
  ) {
    Row(modifier = Modifier.fillMaxSize()) {
      DayBarChart(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        dayValue = day.income,
        monthValue = month.income,
        color = colors.reportsBlue,
      )

      DayBarChart(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        dayValue = day.expenses,
        monthValue = month.expenses,
        color = colors.reportsRed,
      )
    }

    Text(
      modifier = Modifier.padding(DAY_TEXT_PADDING),
      text = day.day.toString(),
      style = textStyle,
      color = colors.tableText,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@get:Stable
private val CalendarDay.isValid
  get() = day >= 1

@Composable
private fun DayBarChart(
  dayValue: Amount,
  monthValue: Amount,
  color: Color,
  modifier: Modifier = Modifier,
): Unit =
  Column(modifier = modifier, verticalArrangement = Arrangement.Bottom) {
    if (dayValue == Zero) return

    val fraction = (dayValue / monthValue).coerceIn(0f, 1f)

    if (dayValue != monthValue) {
      Box(
        modifier =
          Modifier.fillMaxWidth().weight(1f - fraction).background(color.copy(alpha = 0.2f)),
      )
    }

    val heightModifier =
      if (dayValue == monthValue) {
        Modifier.fillMaxHeight()
      } else {
        Modifier.weight(fraction)
      }

    Box(modifier = heightModifier.fillMaxWidth().background(color))
  }

private val CalendarMonthCompactPadding =
  PaddingValues(start = Dimens.VeryLarge, end = Dimens.VeryLarge, bottom = Dimens.VeryLarge)
private val CalendarMonthRegularPadding = PaddingValues(all = Dimens.VeryLarge)

@Composable
internal fun CalendarMonth(
  month: CalendarMonth,
  firstDayOfWeek: DayOfWeek,
  onClickDay: (LocalDate) -> Unit,
  modifier: Modifier = Modifier,
  minSize: Dp = 300.dp,
) {
  val compact = LocalCompactChart.current
  Column(
    modifier =
      modifier
        .background(colors.background, CardShape)
        .widthIn(min = minSize)
        .heightIn(min = minSize)
        .padding(if (compact) CalendarMonthCompactPadding else CalendarMonthRegularPadding),
  ) {
    MonthHeader(
      modifier = Modifier.fillMaxWidth().wrapContentHeight(),
      month = month,
    )

    VerticalSpacer(Dimens.Medium)

    Row(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {
      val weekdays = remember(firstDayOfWeek) { weekdays(firstDayOfWeek) }
      weekdays.fastForEach { day ->
        Text(
          modifier = Modifier.weight(1f),
          text = day.stringShort(),
          textAlign = Center,
          color = colors.textTertiary,
        )
      }
    }

    VerticalSpacer(Dimens.Medium)

    val weeks = remember(month) { month.toWeeks() }
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = LocalTextStyle.current
    // Sizes the day numbers once for the whole month, so they all show at the same size
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
      val density = LocalDensity.current
      val textStyle =
        remember(month, weeks.size, constraints, baseStyle, textMeasurer, density) {
          density.dayTextStyle(month, weeks.size, constraints, baseStyle, textMeasurer)
        }
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TABLE_SPACING),
      ) {
        weeks.fastForEach { week ->
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(TABLE_SPACING),
          ) {
            week.fastForEach { day ->
              DayButton(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                day = day,
                month = month,
                onClick = onClickDay,
                textStyle = textStyle,
              )
            }
          }
        }
      }
    }
  }
}

// The largest size the widest day number fits its cell at
private fun Density.dayTextStyle(
  month: CalendarMonth,
  weekCount: Int,
  constraints: Constraints,
  base: TextStyle,
  textMeasurer: TextMeasurer,
): TextStyle {
  // Without a line height the text is as tall as its font, so the height check holds at any size
  val style = base.copy(fontSize = MAX_DAY_TEXT_SIZE, lineHeight = Unspecified)
  val labels = month.days.filter { it.isValid }.map { it.day.toString() }
  if (labels.isEmpty() || !constraints.hasBoundedWidth) return style

  val gap = TABLE_SPACING.toPx()
  val inset = DAY_TEXT_PADDING.toPx() * 2
  val cellWidth = (constraints.maxWidth - gap * (DAYS_PER_WEEK - 1)) / DAYS_PER_WEEK - inset
  val cellHeight =
    if (constraints.hasBoundedHeight) {
      (constraints.maxHeight - gap * (weekCount - 1)) / weekCount - inset
    } else {
      Float.POSITIVE_INFINITY
    }
  val sizes = labels.map { textMeasurer.measure(it, style, maxLines = 1).size }
  val scale = min(cellWidth / sizes.maxOf { it.width }, cellHeight / sizes.maxOf { it.height })
  // Text doesn't scale exactly with font size and cells round to whole pixels, so leave some slack
  return style.copy(fontSize = MAX_DAY_TEXT_SIZE * (scale * FIT_SLACK).coerceIn(0f, 1f))
}

private fun CalendarMonth.toWeeks(): ImmutableList<ImmutableList<CalendarDay>> {
  val weeks = mutableListOf<ImmutableList<CalendarDay>>()
  val currentWeek = mutableListOf<CalendarDay>()
  for (day in days) {
    currentWeek.add(day)
    if (currentWeek.size == DAYS_PER_WEEK) {
      weeks.add(currentWeek.toImmutableList())
      currentWeek.clear()
    }
  }
  if (currentWeek.isNotEmpty()) {
    // Pads a short last week, so its days keep the same width as the rest
    while (currentWeek.size < DAYS_PER_WEEK) currentWeek.add(PaddingDay)
    weeks.add(currentWeek.toImmutableList())
  }
  return weeks.toImmutableList()
}

private fun weekdays(first: DayOfWeek): List<DayOfWeek> =
  List(DAYS_PER_WEEK) { DayOfWeek.entries[(first.ordinal + it) % DAYS_PER_WEEK] }

private const val DAYS_PER_WEEK = 7
private val PaddingDay = CalendarDay(day = 0, income = Zero, expenses = Zero)
private val TABLE_SPACING = Dimens.Small
private val DAY_TEXT_PADDING = Dimens.Small
private const val FIT_SLACK = 0.95f

// Matches ScaleToFitText's cap, which the day numbers used to size themselves with
private val MAX_DAY_TEXT_SIZE = 100.sp

@Preview
@Composable
private fun PreviewCalendarChart(
  @PreviewParameter(CalendarChartProvider::class) params: ColorParams<CalendarChartParams>,
) =
  PreviewWithColorParams(params) {
    CompositionLocalProvider(LocalCompactChart provides compact) {
      CalendarChart(
        modifier =
          Modifier.background(colors.background, CardShape)
            .width(WIDTH.dp)
            .height(HEIGHT.dp)
            .padding(5.dp),
        data = data,
        onAction = {},
      )
    }
  }

private value class CalendarChartParams(val data: CalendarData, val compact: Boolean)

private class CalendarChartProvider :
  ColorParamsProvider<CalendarChartParams>(
    "One month compact" to CalendarChartParams(ONE_MONTH, compact = true),
    "Three months compact" to CalendarChartParams(THREE_MONTHS, compact = true),
    "One month" to CalendarChartParams(ONE_MONTH, compact = false),
    "Three months" to CalendarChartParams(THREE_MONTHS, compact = false),
  )

@Preview
@Composable
private fun PreviewMonthHeader(
  @PreviewParameter(MonthHeaderProvider::class) params: ColorParams<MonthHeaderParams>,
) =
  PreviewWithColorParams(params) {
    CompositionLocalProvider(LocalCompactChart provides compact) {
      MonthHeader(month = month)
    }
  }

private value class MonthHeaderParams(val month: CalendarMonth, val compact: Boolean)

private class MonthHeaderProvider :
  ColorParamsProvider<MonthHeaderParams>(
    "No expenses" to MonthHeaderParams(JAN_2025.copy(expenses = Zero), compact = false),
    "Compact" to MonthHeaderParams(JAN_2025, compact = true),
  )

@Preview
@Composable
private fun PreviewCalendarSummary(
  @PreviewParameter(CalendarSummaryProvider::class) params: ColorParams<CalendarSummaryParams>,
) =
  PreviewWithColorParams(params) {
    CompositionLocalProvider(LocalCompactChart provides compact) {
      CalendarSummary(data = data)
    }
  }

private value class CalendarSummaryParams(val data: CalendarData, val compact: Boolean)

private class CalendarSummaryProvider :
  ColorParamsProvider<CalendarSummaryParams>(
    "One month" to CalendarSummaryParams(ONE_MONTH, compact = false),
    "Three months" to CalendarSummaryParams(THREE_MONTHS, compact = false),
    "Three months compact" to CalendarSummaryParams(THREE_MONTHS, compact = true),
  )

@Preview
@Composable
private fun PreviewDayButton(
  @PreviewParameter(DayButtonProvider::class) params: ColorParams<DayButtonParams>,
) =
  PreviewWithColorParams(params) {
    CompositionLocalProvider(LocalCompactChart provides false) {
      DayButton(
        modifier = Modifier.size(size),
        day = day,
        month = month,
        onClick = {},
        textStyle = TextStyle(fontFamily = fontFamily, fontSize = textSizes.heading),
      )
    }
  }

private value class DayButtonParams(
  val day: CalendarDay,
  val month: CalendarMonth,
  val size: Dp = 100.dp,
)

private class DayButtonProvider :
  ColorParamsProvider<DayButtonParams>(
    "Both" to
      DayButtonParams(
        day = day(day = 26, income = 5345.67, expenses = 1234.56),
        month =
          JAN_2025.copy(income = Amount(value = 10345.89), expenses = Amount(value = 3456.90)),
      ),
    "Income" to DayButtonParams(day = day(day = 26, income = 2345.67), month = JAN_2025),
    "Expenses" to DayButtonParams(day = day(day = 26, expenses = 1234.56), month = JAN_2025),
    "Neither" to DayButtonParams(day = day(day = 26), month = JAN_2025),
    "Small" to DayButtonParams(day = day(day = 26), month = JAN_2025, size = 35.dp),
  )

@Preview
@Composable
private fun PreviewCalendarMonth(
  @PreviewParameter(CalendarMonthProvider::class) params: ColorParams<CalendarMonthParams>,
) =
  PreviewWithColorParams(params, isPrivacyEnabled = params.data.isPrivacyEnabled) {
    CompositionLocalProvider(LocalCompactChart provides compact) {
      CalendarMonth(month = month, firstDayOfWeek = MONDAY, onClickDay = {})
    }
  }

private value class CalendarMonthParams(
  val month: CalendarMonth,
  val compact: Boolean,
  val isPrivacyEnabled: Boolean = false,
)

private class CalendarMonthProvider :
  ColorParamsProvider<CalendarMonthParams>(
    "Full" to CalendarMonthParams(month = JAN_2025, compact = false),
    "Private" to CalendarMonthParams(month = JAN_2025, compact = false, isPrivacyEnabled = true),
    "Compact" to CalendarMonthParams(month = JAN_2025, compact = true),
  )

private val JAN_2025 =
  CalendarMonth(
    income = Amount(5678.90),
    expenses = Amount(3456.78),
    month = YearMonth(2025, Month.JANUARY),
    days =
      persistentListOf(
        day(day = -2),
        day(day = -1),
        day(day = 1, income = 301.72),
        day(day = 2, expenses = 25.05),
        day(day = 3, expenses = 152.60),
        day(day = 4),
        day(day = 5, income = 9.99, expenses = 56.63),
        day(day = 6, income = 265, expenses = 227.62),
        day(day = 7, expenses = 10.20),
        day(day = 8, income = 510.52, expenses = 28.1),
        day(day = 9, expenses = 15.2),
        day(day = 10, expenses = 10.2),
        day(day = 11, expenses = 64.78),
        day(day = 12, income = 751.27, expenses = 64.53),
        day(day = 13, income = 80, expenses = 134.85),
        day(day = 14, expenses = 46.66),
        day(day = 15, expenses = 20.4),
        day(day = 16, expenses = 17.85),
        day(day = 17, income = 666.1),
        day(day = 18, income = 714.76, expenses = 745.96),
        day(day = 19, income = 123.45),
        day(day = 20),
        day(day = 21, income = 45.9, expenses = 41.23),
        day(day = 22, expenses = 65.2),
        day(day = 23, expenses = 13.65),
        day(day = 24, income = 589),
        day(day = 25),
        day(day = 26),
        day(day = 27),
        day(day = 28),
        day(day = 29, income = 24, expenses = 24),
        day(day = 30, expenses = 166),
        day(day = 31, income = 2345.67),
      ),
  )

private val ONE_MONTH =
  CalendarData(
    title = "My Calendar",
    start = YearMonth(2025, Month.JANUARY),
    end = YearMonth(2025, Month.JANUARY),
    income = Amount(5795.88),
    expenses = Amount(3822.78),
    firstDayOfWeek = MONDAY,
    months = persistentListOf(JAN_2025),
  )

val THREE_MONTHS =
  CalendarData(
    title = "My Calendar",
    start = YearMonth(2025, Month.JANUARY),
    end = YearMonth(2025, Month.MARCH),
    income = Amount(57958.8),
    expenses = Amount(38227.8),
    firstDayOfWeek = MONDAY,
    months =
      persistentListOf(
        JAN_2025,
        JAN_2025.copy(month = YearMonth(2025, Month.FEBRUARY)),
        JAN_2025.copy(month = YearMonth(2025, Month.MARCH)),
      ),
  )

private fun day(day: Int, income: Number = 0, expenses: Number = 0) =
  CalendarDay(day = day, income = Amount(income.toDouble()), expenses = Amount(expenses.toDouble()))

package aktual.budget.reports.components

import aktual.budget.model.Amount
import aktual.budget.model.Condition
import aktual.budget.model.ConditionSet
import aktual.budget.reports.vm.DateRange
import aktual.budget.reports.vm.PercentageDivisor
import aktual.budget.reports.vm.SummaryChartType
import aktual.budget.reports.vm.SummaryData
import aktual.budget.reports.vm.SummaryFilter
import aktual.budget.reports.vm.SummaryFontSizeMode
import aktual.budget.reports.vm.SummaryNumberSize
import aktual.budget.reports.vm.SummaryReportMeta
import aktual.budget.reports.vm.TimeFrame
import aktual.budget.rules.components.description
import aktual.core.icons.AktualIcons
import aktual.core.icons.CloseBracket
import aktual.core.icons.Equals
import aktual.core.icons.OpenBracket
import aktual.core.icons.Sum
import aktual.core.l10n.Strings
import aktual.core.model.Percent
import aktual.core.model.percent
import aktual.core.model.toFixed
import aktual.core.ui.AktualExposedDropDownMenu
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardShape
import aktual.core.ui.Chip
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HorizontalSpacer
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ProvideSurfaceColor
import aktual.core.ui.ScaleToFitMaxSize
import aktual.core.ui.ScaleToFitText
import aktual.core.ui.checkbox
import aktual.core.ui.formattedString
import aktual.core.ui.formattedText
import aktual.core.ui.stringShort
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize.Max
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month.JANUARY
import kotlinx.datetime.Month.JULY
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

@Composable
internal fun SummaryChart(
  data: SummaryData,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
  includeHeader: Boolean = true,
) =
  Column(modifier = modifier, horizontalAlignment = CenterHorizontally) {
    val compact = LocalCompactChart.current
    if (includeHeader) {
      Header(modifier = Modifier.fillMaxWidth(), data = data)
    }

    if (compact) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Center) {
        when (data) {
          is AveragePerMonth -> CompactAmount(data.average, data.numberSize)
          is AveragePerYear -> CompactAmount(data.average, data.numberSize)
          is AveragePerTransaction -> CompactAmount(data.average, data.numberSize)
          is Percentage -> CompactPercent(data.percent, data.numberSize)
          is Sum -> CompactAmount(data.value, data.numberSize)
        }
      }
    } else {
      when (data) {
        is AveragePerMonth -> RegularPerMonth(data, onAction)
        is AveragePerYear -> RegularPerYear(data, onAction)
        is AveragePerTransaction -> RegularPerTransaction(data, onAction)
        is Percentage -> RegularPercent(data, onAction)
        is Sum -> RegularSum(data, onAction)
      }
    }
  }

@Composable
private fun Header(
  data: SummaryData,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
    Text(text = data.title, style = typography.bodyLarge)

    data.start?.yearMonth?.let { start ->
      data.end?.yearMonth?.let { end ->
        DateRangeText(dateRange(start, end))
      }
    }
  }

@Composable
private fun CompactAmount(
  amount: Amount,
  numberSize: SummaryNumberSize = Dynamic,
) =
  SummaryNumber(
    text = amount.formattedString(includeSign = false),
    color =
      when {
        amount == Zero -> colors.reportsNumberNeutral
        amount.isPositive() -> colors.reportsNumberPositive
        else -> colors.reportsNumberNegative
      },
    numberSize = numberSize,
  )

@Composable
private fun CompactPercent(
  percent: Percent,
  numberSize: SummaryNumberSize = Dynamic,
) =
  SummaryNumber(
    text = percent.toString(decimalPlaces = 2),
    color = if (percent == Zero) colors.reportsNumberNeutral else colors.reportsNumberPositive,
    numberSize = numberSize,
  )

@Composable
private fun SummaryNumber(
  text: String,
  color: Color,
  numberSize: SummaryNumberSize,
  modifier: Modifier = Modifier,
) {
  val matched = if (numberSize == Matched) LocalMatchedNumber.current else null
  ScaleToFitText(
    modifier = modifier.padding(Dimens.Huge),
    style = summaryTextStyle(),
    color = color,
    text = text,
    maxTextSize = if (numberSize is Static) numberSize.fontSize.sp else ScaleToFitMaxSize,
    resolveSize = { fit -> if (matched == null) fit else matched.share(fit) },
  )
}

@Stable
@Composable
@ReadOnlyComposable
private fun summaryTextStyle(style: TextStyle = LocalTextStyle.current) =
  style.copy(fontFeatureSettings = """"tnum", "ss01", "ss04"""")

@Composable
private fun RegularPerMonth(
  data: SummaryData.AveragePerMonth,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
    ShowAs(data, onAction)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f, fill = false).width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = CenterVertically,
        ) {
          SumColumn(data)
          FilterDisplay(data.filter)
        }

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = Strings.reportsSummaryNumMonths,
          fontSize = textSizes.heading,
          textAlign = Center,
        )
      }

      HorizontalSpacer(Dimens.VeryLarge)
      Equals()
      HorizontalSpacer(Dimens.VeryLarge)

      Column(
        modifier = Modifier.width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.total.formattedText(),
          fontSize = textSizes.display,
          textAlign = Center,
        )

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.numMonths.toFixed(2),
          fontSize = textSizes.display,
          textAlign = Center,
        )
      }
    }

    Result { CompactAmount(data.average) }
  }

@Composable
private fun RegularPerYear(
  data: SummaryData.AveragePerYear,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
    ShowAs(data, onAction)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f, fill = false).width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = CenterVertically,
        ) {
          SumColumn(data)
          FilterDisplay(data.filter)
        }

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = Strings.reportsSummaryNumYears,
          fontSize = textSizes.heading,
          textAlign = Center,
        )
      }

      HorizontalSpacer(Dimens.VeryLarge)
      Equals()
      HorizontalSpacer(Dimens.VeryLarge)

      Column(
        modifier = Modifier.width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.total.formattedText(),
          fontSize = textSizes.display,
          textAlign = Center,
        )

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.numYears.toFixed(2),
          fontSize = textSizes.display,
          textAlign = Center,
        )
      }
    }

    Result { CompactAmount(data.average) }
  }

@Composable
private fun RegularPerTransaction(
  data: SummaryData.AveragePerTransaction,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
    ShowAs(data, onAction)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f, fill = false).width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = CenterVertically,
        ) {
          SumColumn(data)
          FilterDisplay(data.filter)
        }

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = Strings.reportsSummaryNumTransactions,
          fontSize = textSizes.heading,
          textAlign = Center,
        )
      }

      HorizontalSpacer(Dimens.VeryLarge)
      Equals()
      HorizontalSpacer(Dimens.VeryLarge)

      Column(
        modifier = Modifier.width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.total.formattedText(),
          fontSize = textSizes.display,
          textAlign = Center,
        )

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.numTransactions.toString(),
          fontSize = textSizes.display,
          textAlign = Center,
        )
      }
    }

    Result { CompactAmount(data.average) }
  }

@Composable
private fun RegularPercent(
  data: SummaryData.Percentage,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
    ShowAs(data, onAction)
    DivisorCheckbox(data, onAction)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f, fill = false).width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = CenterVertically,
        ) {
          SumColumn(data)
          FilterDisplay(data.filter)
        }

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = CenterVertically,
        ) {
          SumColumn(data.divisor)
          FilterDisplay(data.divisorFilter)
        }
      }

      HorizontalSpacer(Dimens.VeryLarge)
      Equals()
      HorizontalSpacer(Dimens.VeryLarge)

      Column(
        modifier = Modifier.width(Max),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.numerator.formattedText(),
          fontSize = textSizes.display,
          textAlign = Center,
        )

        HorizontalDivider(thickness = 2.dp, color = colors.text)

        Text(
          modifier = Modifier.fillMaxWidth(),
          text = data.denominator.formattedText(),
          fontSize = textSizes.display,
          textAlign = Center,
        )
      }
    }

    Result { CompactPercent(data.percent) }
  }

@Composable
private fun RegularSum(
  data: SummaryData.Sum,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
    ShowAs(data, onAction)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = CenterVertically,
    ) {
      SumColumn(data)
      FilterDisplay(data.filter)
    }

    Result { CompactAmount(data.value) }
  }

@Composable
private fun Result(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) =
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = CenterVertically,
  ) {
    Equals()
    HorizontalSpacer(Dimens.VeryLarge)
    Box(modifier = Modifier.width(250.dp)) { content() }
  }

@Composable
private fun ShowAs(
  data: SummaryData,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) =
  Row(modifier = modifier.wrapContentSize(), verticalAlignment = CenterVertically) {
    Text(text = Strings.reportsSummaryShowAs)

    HorizontalSpacer(Dimens.Medium)

    val chartTypeMap: ImmutableMap<String, SummaryChartType> =
      SummaryChartType.entries.associateBy { it.label() }.toImmutableMap()

    val currentType =
      when (data) {
        is AveragePerMonth -> AveragePerMonth
        is AveragePerYear -> AveragePerYear
        is AveragePerTransaction -> AveragePerTransaction
        is Percentage -> Percentage
        is Sum -> SummaryChartType.Sum
      }

    // Summary charts are always drawn on a table card
    ProvideSurfaceColor(colors.background) {
      AktualExposedDropDownMenu(
        modifier = Modifier.wrapContentSize(),
        value = currentType.label(),
        options = chartTypeMap.keys.toImmutableList(),
        onValueChange = { string ->
          val type = chartTypeMap.getValue(string)
          onAction(ChartAction.SetSummaryType(type))
        },
      )
    }
  }

@Composable
private fun SumColumn(range: DateRange) =
  Column(
    modifier = Modifier.wrapContentSize(),
    horizontalAlignment = CenterHorizontally,
  ) {
    range.start?.let { Text(text = string(it), color = colors.textTertiary) }

    Icon(
      modifier = Modifier.size(50.dp),
      imageVector = AktualIcons.Sum,
      contentDescription = null,
    )

    range.end?.let { Text(text = string(it), color = colors.textTertiary) }
  }

@Composable
private fun DivisorCheckbox(
  data: SummaryData.Percentage,
  onAction: OnAction<ChartAction>,
  modifier: Modifier = Modifier,
) {
  Row(modifier = modifier, verticalAlignment = CenterVertically) {
    Checkbox(
      modifier = Modifier.minimumInteractiveComponentSize(),
      checked = data.divisor is AllTime,
      onCheckedChange = { newValue -> onAction(ChartAction.SetAllTimeDivisor(newValue)) },
      colors = colors.checkbox(),
    )

    HorizontalSpacer(Dimens.Medium)

    Text(
      modifier = Modifier.weight(1f),
      text = Strings.reportsSummaryAllTimeDivisor,
    )
  }
}

@Composable
private fun FilterDisplay(filter: SummaryFilter) =
  Row(modifier = Modifier.wrapContentSize(), verticalAlignment = CenterVertically) {
    Icon(
      modifier = Modifier.size(50.dp),
      imageVector = AktualIcons.OpenBracket,
      contentDescription = null,
    )

    val conditions = filter.conditions.conditions
    if (conditions.isEmpty()) {
      Text(
        modifier = Modifier.weight(1f, fill = false),
        text = Strings.reportsSummaryAll,
        fontSize = textSizes.heading,
        textAlign = Center,
        color = colors.accentText,
      )
    } else {
      Column(
        modifier = Modifier.weight(1f, fill = false),
        horizontalAlignment = CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
      ) {
        if (conditions.size > 1) {
          Text(
            text =
              if (filter.conditions.op == Or) {
                Strings.commonMatchAny
              } else {
                Strings.commonMatchAll
              },
            style = typography.bodySmall,
            color = colors.textTertiary,
          )
        }
        conditions.fastForEach { condition ->
          Chip(text = condition.description(filter.names), size = Small)
        }
      }
    }

    Icon(
      modifier = Modifier.size(50.dp),
      imageVector = AktualIcons.CloseBracket,
      contentDescription = null,
    )
  }

@Composable
private fun Equals(modifier: Modifier = Modifier) =
  Icon(
    modifier = modifier.size(50.dp),
    imageVector = AktualIcons.Equals,
    contentDescription = null,
  )

// E.g. "Jan 24"
@Composable
private fun string(date: LocalDate): String {
  val month = date.month.stringShort()
  val year = date.year.toString().substring(startIndex = 2)
  return "$month $year"
}

@Composable
fun SummaryChartType.label(): String =
  when (this) {
    SummaryChartType.Sum -> Strings.reportsSummarySum
    AveragePerMonth -> Strings.reportsSummaryPerMonth
    AveragePerYear -> Strings.reportsSummaryPerYear
    AveragePerTransaction -> Strings.reportsSummaryPerTransaction
    Percentage -> Strings.reportsSummaryPercentage
  }

@Composable
fun SummaryFontSizeMode.label(): String =
  when (this) {
    Matched -> Strings.reportsSummaryNumberSizeMatched
    Static -> Strings.reportsSummaryNumberSizeStatic
    Dynamic,
    Unknown -> Strings.reportsSummaryNumberSizeDynamic
  }

@Preview
@Composable
private fun PreviewSummaryChart(
  @PreviewParameter(SummaryChartProvider::class) params: ColorParams<SummaryChartParams>,
) =
  PreviewWithColorParams(params, isPrivacyEnabled = params.data.private) {
    CompositionLocalProvider(LocalCompactChart provides compact) {
      SummaryChart(
        modifier =
          Modifier.background(colors.background, CardShape)
            .width(WIDTH.dp)
            .let { m -> if (compact) m.height(300.dp) else m }
            .padding(5.dp),
        data = data,
        onAction = {},
      )
    }
  }

private data class SummaryChartParams(
  val data: SummaryData,
  val compact: Boolean,
  val private: Boolean = false,
)

private class SummaryChartProvider :
  ColorParamsProvider<SummaryChartParams>(
    "Sum compact" to SummaryChartParams(SUM_DATA, compact = true),
    "Sum static size" to
      SummaryChartParams(
        SUM_DATA.copy(numberSize = SummaryNumberSize.Static(fontSize = 32.0)),
        compact = true,
      ),
    "Sum" to SummaryChartParams(SUM_DATA, compact = false),
    "Sum private" to SummaryChartParams(SUM_DATA, compact = false, private = true),
    "Sum filtered" to SummaryChartParams(SUM_DATA.copy(filter = PREVIEW_FILTER), compact = false),
    "Percent filtered" to
      SummaryChartParams(
        PERCENT_DATA.copy(filter = PREVIEW_FILTER, divisorFilter = PREVIEW_DIVISOR_FILTER),
        compact = false,
      ),
    "Percent compact" to SummaryChartParams(PERCENT_DATA, compact = true),
    "Per month compact" to SummaryChartParams(PER_MONTH_DATA, compact = true),
    "Per month" to SummaryChartParams(PER_MONTH_DATA, compact = false),
    "Per year compact" to SummaryChartParams(PER_YEAR_DATA, compact = true),
    "Per year" to SummaryChartParams(PER_YEAR_DATA, compact = false),
    "Per transaction compact" to SummaryChartParams(PER_TRANSACTION_DATA, compact = true),
    "Per transaction" to SummaryChartParams(PER_TRANSACTION_DATA, compact = false),
    "Per transaction private" to
      SummaryChartParams(PER_TRANSACTION_DATA, compact = false, private = true),
    "Percent all time" to
      SummaryChartParams(
        PERCENT_DATA.copy(divisor = AllTime),
        compact = false,
        private = true,
      ),
    "Percent specific" to
      SummaryChartParams(
        PERCENT_DATA.copy(divisor = PercentageDivisor.Specific(START_DATE, END_DATE)),
        compact = false,
        private = true,
      ),
  )

private val PREVIEW_FILTER =
  SummaryFilter(
    conditions =
      ConditionSet(
        listOf(
          Condition(Category, OneOf, JsonArray(listOf(JsonPrimitive("food")))),
          Condition(Notes, Contains, JsonPrimitive("weekly shop")),
        ),
        op = Or,
      ),
    names = persistentMapOf("food" to "Food", "spending" to "Spending"),
  )

private val PREVIEW_DIVISOR_FILTER =
  PREVIEW_FILTER.copy(
    conditions =
      ConditionSet(
        listOf(Condition(CategoryGroup, OneOf, JsonArray(listOf(JsonPrimitive("spending"))))),
      ),
  )

private val SUM_DATA =
  SummaryData.Sum(title = "My Sum Summary", start = START_DATE, end = END_DATE, value = AMOUNT)

private val PER_MONTH_DATA =
  SummaryData.AveragePerMonth(
    title = "My Per-Month Summary",
    start = START_DATE,
    end = END_DATE,
    numMonths = 18.19f,
    total = Amount(6198.55),
    average = Amount(340.70),
  )

private val PER_YEAR_DATA =
  SummaryData.AveragePerYear(
    title = "My Per-Year Summary",
    start = START_DATE,
    end = END_DATE,
    numYears = 1.52f,
    total = Amount(6198.55),
    average = Amount(4078.00),
  )

val PER_TRANSACTION_DATA =
  SummaryData.AveragePerTransaction(
    title = "My Per-Transaction Summary",
    start = START_DATE,
    end = END_DATE,
    numTransactions = 1327,
    total = Amount(6198.55),
    average = Amount(4.67),
  )

private val PERCENT_DATA =
  SummaryData.Percentage(
    title = "My Percent Summary",
    start = START_DATE,
    end = END_DATE,
    numerator = Amount(6198.55),
    denominator = Amount(4043.87),
    percent = 153.28.percent,
    divisor = AllTime,
  )

val PER_TRANSACTION_META =
  SummaryReportMeta(
    conditions = emptyList(),
    conditionsOp = And,
    timeFrame =
      TimeFrame(start = YearMonth(2024, JANUARY), end = YearMonth(2025, JULY), mode = Static),
    content = """{"type":"avgPerTransact","fontSize":98}""",
  )

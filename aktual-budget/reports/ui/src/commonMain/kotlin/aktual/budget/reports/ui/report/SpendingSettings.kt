package aktual.budget.reports.ui.report

import aktual.budget.reports.components.YearMonthPicker
import aktual.budget.reports.components.label
import aktual.budget.reports.vm.DateRangeMode
import aktual.budget.reports.vm.QueryEditorData
import aktual.budget.reports.vm.SpendingAverageRange
import aktual.budget.reports.vm.SpendingMode
import aktual.budget.reports.vm.SpendingReportMeta
import aktual.budget.reports.vm.dateRangeMode
import aktual.budget.reports.vm.resolveMonths
import aktual.budget.reports.vm.spendingMode
import aktual.budget.reports.vm.withCompare
import aktual.budget.reports.vm.withCompareTo
import aktual.budget.reports.vm.withDateRangeMode
import aktual.budget.rules.components.QuerySheetPage
import aktual.core.l10n.Strings
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HorizontalSpacer
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SectionLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.YearMonth
import kotlinx.datetime.YearMonthRange

// packages/desktop-client/src/components/reports/reports/Spending.tsx
@Composable
internal fun SpendingSettings(
  meta: SpendingReportMeta,
  editorData: QueryEditorData?,
  onEdit: ((SpendingReportMeta) -> SpendingReportMeta) -> Unit,
  onDismiss: () -> Unit,
) {
  var pickAverageRange by rememberSaveable { mutableStateOf(false) }

  if (pickAverageRange) {
    OptionSheet(
      title = Strings.reportsSpendingAverageRange,
      options = AVERAGE_RANGES,
      selected = meta.averageRange ?: Default,
      isEnabled = { true },
      label = { it.label() },
      onSelect = { range -> onEdit { it.copy(averageRange = range) } },
      onDismiss = { pickAverageRange = false },
    )
    return
  }

  FilteredReportSettings(
    timeFrame = null,
    conditions = meta.conditions.orEmpty().toImmutableList(),
    conditionsOp = meta.conditionsOp ?: And,
    editorData = editorData,
    onTimeFrame = {},
    onConditions = { conditions, op ->
      onEdit { it.copy(conditions = conditions, conditionsOp = op) }
    },
    onDismiss = onDismiss,
    showTimeFrame = false,
  ) {
    SpendingDisplay(meta, editorData, onEdit, onPickAverageRange = { pickAverageRange = true })
  }
}

// What's compared, above the filters
@Suppress("UnusedReceiverParameter")
@Composable
private fun ColumnScope.SpendingDisplay(
  meta: SpendingReportMeta,
  editorData: QueryEditorData?,
  onEdit: ((SpendingReportMeta) -> SpendingReportMeta) -> Unit,
  onPickAverageRange: () -> Unit,
) {
  Column {
    SectionLabel(Strings.commonMode)
    AktualSlidingToggleButton(
      modifier = Modifier.fillMaxWidth(),
      selected = meta.spendingMode,
      options = SPENDING_MODES,
      onSelect = { mode -> onEdit { it.copy(mode = mode) } },
      string = { it.label() },
    )
  }

  if (editorData != null) {
    Column {
      SectionLabel(Strings.reportsFormulaQueryTimeFrame)
      AktualSlidingToggleButton(
        modifier = Modifier.fillMaxWidth(),
        selected = meta.dateRangeMode,
        options = DATE_RANGE_MODES,
        onSelect = { mode -> onEdit { it.withDateRangeMode(mode, editorData.currentMonth) } },
        string = {
          if (it == Live) Strings.reportsDateConfigLive else Strings.reportsDateConfigStatic
        },
      )
    }

    CompareMonths(meta, editorData, onEdit)
  }

  if (meta.spendingMode == Average) {
    Section(label = Strings.reportsSpendingCompareTo) {
      SettingValueRow(
        label = Strings.reportsSpendingAverageRange,
        value = (meta.averageRange ?: Default).label(),
        onClick = onPickAverageRange,
      )
    }
  }
}

// Shows the months that are charted, which for a live report aren't always the saved ones
@Composable
private fun CompareMonths(
  meta: SpendingReportMeta,
  editorData: QueryEditorData,
  onEdit: ((SpendingReportMeta) -> SpendingReportMeta) -> Unit,
) {
  val current = editorData.currentMonth
  val [compare, compareTo] = meta.resolveMonths(current)
  val range =
    YearMonthRange(
      minOf(editorData.months.start, compare, compareTo),
      maxOf(editorData.months.endInclusive, compare, compareTo),
    )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    MonthColumn(
      modifier = Modifier.weight(1f),
      label = Strings.reportsSpendingCompare,
      month = compare,
      range = range,
      onChange = { month -> onEdit { it.withCompare(month) } },
    )
    if (meta.spendingMode == SingleMonth) {
      MonthColumn(
        modifier = Modifier.weight(1f),
        label = Strings.reportsSpendingCompareTo,
        month = compareTo,
        range = range,
        onChange = { month -> onEdit { it.withCompareTo(month, current) } },
      )
    } else {
      // Keeps the picker the same size in every mode
      HorizontalSpacer(weight = 1f)
    }
  }
}

@Composable
private fun MonthColumn(
  label: String,
  month: YearMonth,
  range: YearMonthRange,
  onChange: (YearMonth) -> Unit,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier) {
    SectionLabel(label)
    YearMonthPicker(
      modifier = Modifier.fillMaxWidth(),
      value = month,
      range = range,
      onValueChange = onChange,
    )
  }

@Composable
private fun SpendingMode.label(): String =
  when (this) {
    Budget -> Strings.commonBudgeted
    Average -> Strings.commonAverage
    SingleMonth,
    Unknown -> Strings.reportsSpendingModeSingleMonth
  }

private val SPENDING_MODES = persistentListOf<SpendingMode>(SingleMonth, Budget, Average)

private val DATE_RANGE_MODES = persistentListOf<DateRangeMode>(Live, Static)

private val AVERAGE_RANGES =
  (SpendingAverageRange.SupportedMonths.map(SpendingAverageRange::LastMonths) +
      listOf(SpendingAverageRange.YearToDate, SpendingAverageRange.AllTime))
    .toImmutableList()

@Preview
@Composable
private fun PreviewSpendingSettings(
  @PreviewParameter(SpendingMetaProvider::class) params: ColorParams<SpendingReportMeta>,
) =
  PreviewWithColorParams(params) {
    QuerySheetPage(title = Strings.reportsChartSettings, close = {}) {
      SpendingDisplay(
        meta = this@PreviewWithColorParams,
        editorData = PREVIEW_QUERY_DATA,
        onEdit = {},
        onPickAverageRange = {},
      )
    }
  }

private class SpendingMetaProvider :
  ColorParamsProvider<SpendingReportMeta>(
    "Single month" to SpendingReportMeta(),
    "Budgeted" to SpendingReportMeta(mode = Budget),
    "Average" to SpendingReportMeta(mode = Average, compare = "2025-03", isLive = false),
  )

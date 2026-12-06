package aktual.budget.reports.ui.report

import aktual.budget.model.BalanceType
import aktual.budget.model.CustomReportMode
import aktual.budget.model.GraphType
import aktual.budget.model.GroupBy
import aktual.budget.model.Interval
import aktual.budget.model.SortBy
import aktual.core.l10n.Strings
import androidx.compose.runtime.Composable

@Composable
internal fun CustomReportMode.label(): String =
  when (this) {
    Total -> Strings.commonTotal
    Time -> Strings.reportsCustomEditorModeTime
    Unknown -> Strings.commonUnknown
  }

@Composable
internal fun GraphType.label(): String =
  when (this) {
    TableGraph -> Strings.reportsCustomEditorGraphTable
    BarGraph -> Strings.reportsCustomEditorGraphBar
    StackedBarGraph -> Strings.reportsCustomEditorGraphStackedBar
    LineGraph -> Strings.reportsCustomEditorGraphLine
    AreaGraph -> Strings.reportsCustomEditorGraphArea
    DonutGraph -> Strings.reportsCustomEditorGraphDonut
    BarLineGraph -> Strings.reportsCustomEditorGraphBarLine
    Unknown -> Strings.commonUnknown
  }

@Composable
internal fun GroupBy.label(): String =
  when (this) {
    Category -> Strings.commonCategory
    Group -> Strings.commonGroup
    CategoryGroup -> Strings.reportsCustomEditorSplitCategoryGroup
    Payee -> Strings.commonPayee
    Account -> Strings.commonAccount
    GroupBy.Interval -> Strings.reportsCustomEditorSplitInterval
    Tag -> Strings.commonTag
    Unknown -> Strings.commonUnknown
  }

@Composable
internal fun BalanceType.label(): String =
  when (this) {
    Payment -> Strings.commonPayment
    Deposit -> Strings.commonDeposit
    Net -> Strings.reportsCustomEditorTypeNet
    NetPayment -> Strings.reportsCustomEditorTypeNetPayment
    NetDeposit -> Strings.reportsCustomEditorTypeNetDeposit
    Budgeted -> Strings.commonBudgeted
    Expense -> Strings.commonExpense
    Unknown -> Strings.commonUnknown
  }

@Composable
internal fun Interval.label(): String =
  when (this) {
    Daily -> Strings.commonDaily
    Weekly -> Strings.commonWeekly
    Monthly -> Strings.commonMonthly
    Quarterly -> Strings.reportsCustomEditorIntervalQuarterly
    Yearly -> Strings.commonYearly
    Unknown -> Strings.commonUnknown
  }

@Composable
internal fun SortBy.label(): String =
  when (this) {
    Asc -> Strings.commonAscending
    Desc -> Strings.commonDescending
    Name -> Strings.commonName
    Budget -> Strings.commonBudget
    Unknown -> Strings.commonUnknown
  }

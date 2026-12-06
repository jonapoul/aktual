package aktual.budget.reports.components

import aktual.budget.model.WidgetType
import aktual.core.l10n.Strings
import androidx.compose.runtime.Composable

@Composable
fun WidgetType.string() =
  when (this) {
    NetWorth -> Strings.reportsChooseTypeNetWorth
    CashFlow -> Strings.reportsChooseTypeCashFlow
    Spending -> Strings.commonSpending
    Custom -> Strings.commonCustom
    Markdown -> Strings.reportsChooseTypeMarkdown
    Summary -> Strings.commonSummary
    Calendar -> Strings.reportsChooseTypeCalendar
    BudgetAnalysis -> Strings.reportsChooseTypeBudgetAnalysis
    Formula -> Strings.commonFormula
    Crossover -> Strings.reportsChooseTypeCrossover
    Sankey -> Strings.reportsChooseTypeSankey
    BalanceForecast -> Strings.reportsChooseTypeBalanceForecast
    AgeOfMoney -> Strings.reportsChooseTypeAgeOfMoney
    MonteCarlo -> Strings.reportsChooseTypeMonteCarlo
    Unknown -> Strings.commonUnknown
  }

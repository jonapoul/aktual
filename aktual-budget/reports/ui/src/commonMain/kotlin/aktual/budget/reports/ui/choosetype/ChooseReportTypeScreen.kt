package aktual.budget.reports.ui.choosetype

import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.model.WidgetType
import aktual.budget.reports.components.ChartHeight
import aktual.budget.reports.components.ChartPadding
import aktual.budget.reports.components.JUL_2025
import aktual.budget.reports.components.PER_TRANSACTION_DATA
import aktual.budget.reports.components.PREVIEW_AGE_OF_MONEY_DATA
import aktual.budget.reports.components.PREVIEW_BALANCE_FORECAST_DATA
import aktual.budget.reports.components.PREVIEW_BUDGET_ANALYSIS_DATA
import aktual.budget.reports.components.PREVIEW_CASH_FLOW_DATA
import aktual.budget.reports.components.PREVIEW_CROSSOVER_DATA
import aktual.budget.reports.components.PREVIEW_CUSTOM_DATA
import aktual.budget.reports.components.PREVIEW_FORMULA_DATA
import aktual.budget.reports.components.PREVIEW_MONTE_CARLO_DATA
import aktual.budget.reports.components.PREVIEW_NET_WORTH_DATA
import aktual.budget.reports.components.PREVIEW_SANKEY_DATA
import aktual.budget.reports.components.PREVIEW_SHORT_TEXT_DATA
import aktual.budget.reports.components.ReportChart
import aktual.budget.reports.components.THREE_MONTHS
import aktual.budget.reports.components.dashboardItem
import aktual.budget.reports.components.string
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.choosetype.ChooseReportTypeDialog
import aktual.budget.reports.vm.choosetype.ChooseReportTypeViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.NewCustomReportNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.disabledIf
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.collectLatest

@Composable
fun ChooseReportTypeScreen(
  page: DashboardPageId,
  back: BackNavigator,
  toReport: (WidgetId) -> Unit,
  toNewCustomReport: NewCustomReportNavigator,
  viewModel: ChooseReportTypeViewModel = chooseReportTypeViewModel(page),
) {
  val currentToReport by rememberUpdatedState(toReport)
  LaunchedEffect(Unit) {
    viewModel.shouldNavigateEvent.collectLatest { event -> currentToReport(event.id) }
  }

  val dialog by viewModel.dialog.collectAsStateWithLifecycle()
  val types by viewModel.types.collectAsStateWithLifecycle()

  ChooseReportTypeScaffold(
    types = types,
    dialog = dialog,
    onAction = { action ->
      when (action) {
        Back -> back()
        is Create if action.type == Custom -> toNewCustomReport(page)
        is Create -> viewModel.createReport(action.type)
        ShowDisabledDialog -> viewModel.show(UnsupportedType)
        DismissDialog -> viewModel.hideDialogs()
      }
    },
  )
}

@Composable
private fun chooseReportTypeViewModel(page: DashboardPageId) =
  assistedMetroViewModel<ChooseReportTypeViewModel, ChooseReportTypeViewModel.Factory>(
    key = page.value,
    createViewModel = { create(page) },
  )

@Composable
internal fun ChooseReportTypeScaffold(
  types: ImmutableList<WidgetType>,
  dialog: ChooseReportTypeDialog?,
  onAction: OnAction<ChooseReportTypeAction>,
  modifier: Modifier = Modifier,
) {
  val lazyListState = rememberLazyListState()
  val hazeState = rememberHazedTopBarState()
  Scaffold(
    modifier = modifier,
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, lazyListState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = { onAction(Back) }) },
        title = { Text(Strings.reportsChooseTypeTitle) },
      )
    },
  ) { innerPadding ->
    ChooseReportTypeContent(
      modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
      types = types,
      dialog = dialog,
      contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
      lazyListState = lazyListState,
      onAction = onAction,
    )
  }
}

@Composable
private fun ChooseReportTypeContent(
  types: ImmutableList<WidgetType>,
  dialog: ChooseReportTypeDialog?,
  onAction: OnAction<ChooseReportTypeAction>,
  contentPadding: PaddingValues,
  lazyListState: LazyListState,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize()) {
    LimitedWidthBox(
      modifier = Modifier.fillMaxWidth().background(colors.backgroundPage),
      contentPadding = contentPadding,
    ) { padding ->
      LazyColumn(
        modifier =
          Modifier.fillMaxWidth()
            .scrollbar(lazyListState, contentPadding)
            .padding(horizontal = Dimens.ScreenPadding),
        state = lazyListState,
        verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
        contentPadding = padding,
      ) {
        items(types) { type ->
          WidgetType(
            modifier = Modifier.fillMaxWidth(),
            type = type,
            onAction = onAction,
          )
        }

        item { BottomSpacing() }
      }
    }

    ChooseReportTypeDialogs(dialog, onAction)
  }
}

@Composable
private fun WidgetType(
  type: WidgetType,
  onAction: OnAction<ChooseReportTypeAction>,
  modifier: Modifier = Modifier,
) {
  val enabled = type.isEnabled()
  Column(
    modifier =
      modifier
        .dashboardItem(colors)
        .clickable(enabled) { onAction(Create(type)) }
        .padding(ChartPadding),
    verticalArrangement = Arrangement.spacedBy(Dimens.Large),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Large)) {
      Text(
        modifier = Modifier.weight(1f),
        text = type.string(),
        color = colors.text.disabledIf(!enabled),
        style = typography.titleLarge,
      )

      if (!enabled) {
        AktualIconButton(
          kind = Destructive,
          imageVector = AktualIcons.AlertTriangle,
          contentDescription = Strings.reportsChooseTypeDisabled,
          onClick = { onAction(ShowDisabledDialog) },
        )
      }
    }

    ReportChart(
      modifier = Modifier.fillMaxWidth().height(ChartHeight),
      data = type.sampleData(),
      compact = true,
      includeHeader = false,
      onAction = {},
    )
  }
}

@Stable
private fun WidgetType.sampleData(): ChartData =
  when (this) {
    NetWorth -> PREVIEW_NET_WORTH_DATA
    CashFlow -> PREVIEW_CASH_FLOW_DATA
    Spending -> JUL_2025
    Custom -> PREVIEW_CUSTOM_DATA
    Markdown -> PREVIEW_SHORT_TEXT_DATA
    Summary -> PER_TRANSACTION_DATA
    Calendar -> THREE_MONTHS
    BudgetAnalysis -> PREVIEW_BUDGET_ANALYSIS_DATA
    Formula -> PREVIEW_FORMULA_DATA
    Crossover -> PREVIEW_CROSSOVER_DATA
    Sankey -> PREVIEW_SANKEY_DATA
    BalanceForecast -> PREVIEW_BALANCE_FORECAST_DATA
    AgeOfMoney -> PREVIEW_AGE_OF_MONEY_DATA
    MonteCarlo -> PREVIEW_MONTE_CARLO_DATA
    Unknown -> error("No sample data for $this")
  }

@Stable
private fun WidgetType.isEnabled(): Boolean =
  when (this) {
    Unknown -> false

    NetWorth,
    CashFlow,
    Spending,
    Markdown,
    Summary,
    Calendar,
    Custom,
    Formula,
    Crossover,
    BudgetAnalysis,
    Sankey,
    BalanceForecast,
    MonteCarlo,
    AgeOfMoney -> true
  }

@PortraitPreview
@Composable
private fun PreviewChooseReportTypeScaffold(
  @PreviewParameter(ChooseReportTypeScaffoldParameters::class)
  params: ColorParams<ChooseReportTypeScaffoldParams>,
) =
  PreviewWithColorParams(params) {
    ChooseReportTypeScaffold(types = WidgetType.known, dialog = dialog, onAction = {})
  }

private data class ChooseReportTypeScaffoldParams(val dialog: ChooseReportTypeDialog?)

private class ChooseReportTypeScaffoldParameters :
  ColorParamsProvider<ChooseReportTypeScaffoldParams>(
    "Default" to ChooseReportTypeScaffoldParams(dialog = null),
    "Unsupported" to ChooseReportTypeScaffoldParams(dialog = UnsupportedType),
  )

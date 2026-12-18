package aktual.budget.reports.ui.report

import aktual.budget.model.WidgetId
import aktual.budget.reports.components.ChartAction
import aktual.budget.reports.components.ChartInfoSheet
import aktual.budget.reports.components.ChartPadding
import aktual.budget.reports.components.ChartTags
import aktual.budget.reports.components.ChartZoomState
import aktual.budget.reports.components.PREVIEW_AGE_OF_MONEY_DATA
import aktual.budget.reports.components.ReportChart
import aktual.budget.reports.components.dashboardItem
import aktual.budget.reports.components.info
import aktual.budget.reports.components.rememberChartZoomState
import aktual.budget.reports.components.string
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.Tags
import aktual.budget.reports.ui.montecarlo.MonteCarloReportScreen
import aktual.budget.reports.vm.AgeOfMoneyReportMeta
import aktual.budget.reports.vm.CustomData
import aktual.budget.reports.vm.QueryEditorData
import aktual.budget.reports.vm.SummaryReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.dashboard.isRenamable
import aktual.budget.reports.vm.dashboard.name
import aktual.budget.reports.vm.report.ReportState
import aktual.budget.reports.vm.report.ReportViewModel
import aktual.budget.reports.vm.withAllTimeDivisor
import aktual.budget.reports.vm.withSummaryType
import aktual.core.icons.AktualIcons
import aktual.core.icons.Tuning
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.icons.material.ZoomOut
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.EditScheduleNavigator
import aktual.core.nav.TransactionsNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BackOrDiscardButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.EditFabs
import aktual.core.ui.FailureScreen
import aktual.core.ui.HazedTopBarState
import aktual.core.ui.LoadingScreen
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import aktual.core.ui.SidePanelHost
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isCompactWidth
import aktual.core.ui.rememberHazedTopBarState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
fun ReportScreen(
  id: WidgetId,
  back: BackNavigator,
  toTransactions: TransactionsNavigator,
  toEditSchedule: EditScheduleNavigator,
  viewModel: ReportViewModel = reportViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  if (showOwnScreen(state, id, back, toTransactions)) return

  var hasUnsavedText by rememberSaveable { mutableStateOf(false) }
  var showDiscardDialog by remember { mutableStateOf(false) }
  val calendarDrilldown = rememberCalendarDrilldown(toTransactions)

  val loaded = state as? Loaded
  BackHandler(enabled = hasUnsavedText || loaded?.hasChanges == true) { showDiscardDialog = true }

  // Only the settings sheets pick from it
  val editorData =
    if (loaded?.draft?.hasSettings() == true) {
      viewModel.queryEditorData.collectAsStateWithLifecycle().value
    } else {
      null
    }

  ReportScaffold(
    state = state,
    editorData = editorData,
    onAction = { action ->
      @Suppress("ElseCaseInsteadOfExhaustiveWhen")
      when (action) {
        NavBack ->
          if (hasUnsavedText || viewModel.hasUnsavedChanges()) showDiscardDialog = true else back()
        is Rename -> viewModel.rename(action.name)
        is EditSettings -> viewModel.edit(action.transform)
        SaveSettings -> viewModel.save()
        RevertSettings -> viewModel.discard()
        is Chart ->
          when (val chart = action.action) {
            is SetUnsavedText -> hasUnsavedText = chart.hasUnsavedText
            is ClickCalendarDay -> calendarDrilldown(chart)
            is EditSchedule -> toEditSchedule(chart.id)
            else -> viewModel.onChartAction(chart)
          }
        else -> Unit
      }
    },
  )

  if (showDiscardDialog) {
    DiscardChangesDialog(
      message =
        if (hasUnsavedText) {
          Strings.reportsTextDiscardMessage
        } else {
          Strings.reportsCustomEditorDiscardMessage
        },
      onDiscard = {
        showDiscardDialog = false
        viewModel.discard()
        back()
      },
      onCancel = { showDiscardDialog = false },
    )
  }
}

private fun ReportViewModel.onChartAction(action: ChartAction) =
  when (action) {
    is SaveText -> saveText(action.content, action.align)
    is SetSummaryType -> editSummary { it.withSummaryType(action.type) }
    is SetAllTimeDivisor -> editSummary { it.withAllTimeDivisor(action.allTime) }
    is SetUnsavedText,
    is ClickCalendarDay,
    is EditSchedule,
    is DrillDown -> Unit
  }

private fun ReportViewModel.editSummary(transform: (SummaryReportMeta) -> SummaryReportMeta) =
  edit { meta ->
    if (meta is SummaryReportMeta) transform(meta) else meta
  }

// Some reports have their own screen, with its own view model. Returns whether it showed one
@Composable
private fun showOwnScreen(
  state: ReportState,
  id: WidgetId,
  back: BackNavigator,
  toTransactions: TransactionsNavigator,
): Boolean {
  when (state) {
    MonteCarlo -> MonteCarloReportScreen(id = id, back = back)
    Formula -> FormulaReportScreen(id = id, back = back)
    Custom -> CustomReportScreen(id = id, back = back, toTransactions = toTransactions)
    Loading,
    NotFound,
    is Loaded -> return false
  }
  return true
}

@Composable
internal fun DiscardChangesDialog(message: String, onDiscard: () -> Unit, onCancel: () -> Unit) =
  AktualAlertDialog(
    title = Strings.commonDiscardChanges,
    highlight = colors.warningText,
    onDismissRequest = onCancel,
    buttons = {
      DialogTextButton(text = Strings.commonKeepEditing, onClick = onCancel)
      DialogTextButton(
        kind = Destructive,
        text = Strings.commonDiscard,
        onClick = onDiscard,
      )
    },
    content = { Text(message) },
  )

@Composable
private fun reportViewModel(id: WidgetId) =
  assistedMetroViewModel<ReportViewModel, ReportViewModel.Factory>(key = id.value) { create(id) }

@Composable
internal fun ReportScaffold(
  state: ReportState,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
  editorData: QueryEditorData? = null,
  isWide: Boolean = !isCompactWidth(),
) {
  val loaded = state as? Loaded
  val data = loaded?.data
  val zoom = rememberChartZoomState(data)
  val info = data?.info() ?: persistentListOf()
  var showInfo by remember { mutableStateOf(false) }
  var showSettings by remember { mutableStateOf(false) }
  val hazeState = rememberHazedTopBarState()

  if (showInfo) {
    ChartInfoSheet(info = info, onDismiss = { showInfo = false })
  }

  val settingsSheet = loaded?.draft?.settingsSheet()
  if (!isWide && showSettings && settingsSheet != null) {
    SheetHost(onDismiss = { showSettings = false }) { host ->
      settingsSheet(
        editorData,
        { transform -> onAction(Action.EditSettings(transform)) },
        host.dismiss,
      )
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      ReportTopBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollOffset = { 0f }),
        loaded = loaded,
        zoom = zoom,
        hasInfo = info.isNotEmpty(),
        onShowInfo = { showInfo = true },
        onShowSettings = { showSettings = !(isWide && showSettings) },
        onAction = onAction,
      )
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize()) {
      ReportBody(
        modifier = Modifier.weight(1f),
        state = state,
        hazeState = hazeState,
        innerPadding = innerPadding,
        zoom = zoom,
        onSave = {
          showSettings = false
          onAction(SaveSettings)
        },
        onAction = onAction,
      )
      if (isWide) {
        SettingsPanel(
          modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
          settingsSheet = settingsSheet.takeIf { showSettings },
          editorData = editorData,
          onAction = onAction,
          onDismiss = { showSettings = false },
        )
      }
    }
  }
}

// Shows beside the chart, so changes show in it straight away. Keeps the last settings while it
// slides out
@Composable
private fun SettingsPanel(
  settingsSheet: SettingsSheet?,
  editorData: QueryEditorData?,
  onAction: OnAction<Action>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var lastSheet by remember { mutableStateOf(settingsSheet) }
  if (settingsSheet != null) lastSheet = settingsSheet
  AnimatedVisibility(
    modifier = modifier,
    visible = settingsSheet != null,
    enter = slideInHorizontally { it } + expandHorizontally(expandFrom = Alignment.Start),
    exit = slideOutHorizontally { it } + shrinkHorizontally(shrinkTowards = Alignment.Start),
  ) {
    val sheet = lastSheet ?: return@AnimatedVisibility
    SidePanelHost(modifier = Modifier.width(SettingsPanelWidth), onDismiss = onDismiss) { host ->
      sheet(editorData, { transform -> onAction(Action.EditSettings(transform)) }, host.dismiss)
    }
  }
}

private val SettingsPanelWidth = 360.dp

@Composable
private fun ReportBody(
  state: ReportState,
  hazeState: HazedTopBarState,
  innerPadding: PaddingValues,
  zoom: ChartZoomState,
  onSave: () -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  val loaded = state as? Loaded
  Box(modifier = modifier.fillMaxHeight()) {
    PageBackground()
    ReportContent(
      modifier = Modifier.hazedTopBarContent(hazeState, innerPadding).fillMaxSize(),
      contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
      state = state,
      zoom = zoom,
      onAction = onAction,
    )

    val hasChanges = loaded?.hasChanges == true
    Column(modifier = Modifier.align(BottomCenter)) {
      EditFabs(
        saveText = Strings.commonSave,
        discardText = Strings.commonDiscard,
        onSave = onSave,
        onDiscard = { onAction(RevertSettings) },
        isSaveVisible = hasChanges,
        saveModifier = Modifier.testTag(Tags.SaveReport),
        discardModifier = Modifier.testTag(Tags.RevertReport),
      )
      BottomSpacing()
    }
  }
}

@Composable
private fun ReportTopBar(
  loaded: ReportState.Loaded?,
  zoom: ChartZoomState,
  hasInfo: Boolean,
  onShowInfo: () -> Unit,
  onShowSettings: () -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  val data = loaded?.data
  val hasChanges = loaded?.hasChanges == true
  AktualTopAppBar(
    modifier = modifier,
    navigationIcon = {
      BackOrDiscardButton(
        modifier = Modifier.testTag(Tags.DiscardReport),
        hasChanges = hasChanges,
        discardText = Strings.commonDiscard,
        onBack = { onAction(NavBack) },
        onDiscard = { onAction(NavBack) },
      )
    },
    title = {
      Column {
        Text(
          text =
            when {
              data is CustomData && data.title.isNotBlank() -> data.title
              loaded != null -> loaded.item.name?.takeIf { it.isNotBlank() } ?: loaded.type.string()
              else -> Strings.commonReports
            },
        )
        AnimatedVisibility(visible = hasChanges) {
          Text(
            text = Strings.reportsCustomEditorUnsaved,
            style = typography.labelMedium,
            color = colors.warningText,
          )
        }
      }
    },
    actions = {
      if (zoom.isZoomed) {
        AktualIconButton(
          modifier = Modifier.testTag(ChartTags.ResetZoom),
          imageVector = MaterialIcons.ZoomOut,
          contentDescription = Strings.reportsResetZoom,
          onClick = zoom::reset,
        )
      }
      if (loaded?.draft?.hasSettings() == true) {
        AktualIconButton(
          modifier = Modifier.testTag(ChartTags.ChartSettings),
          imageVector = AktualIcons.Tuning,
          contentDescription = Strings.reportsChartSettings,
          onClick = onShowSettings,
        )
      }
      val canRename = loaded != null && loaded.item.isRenamable
      if (loaded != null && (canRename || hasInfo)) {
        ReportMenu(
          name = loaded.item.name.orEmpty(),
          onRename =
            if (canRename) {
              { name -> onAction(Action.Rename(loaded.item, name)) }
            } else {
              null
            },
          onShowInfo = if (hasInfo) onShowInfo else null,
        )
      }
    },
  )
}

@Composable
private fun ReportContent(
  state: ReportState,
  contentPadding: PaddingValues,
  zoom: ChartZoomState,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.padding(contentPadding).padding(Dimens.ScreenPadding)) {
    val contentModifier = Modifier.fillMaxWidth().weight(1f)
    when (state) {
      Loading -> LoadingScreen(contentModifier)

      NotFound ->
        FailureScreen(
          modifier = contentModifier,
          title = Strings.reportsNotFound,
          reason = null,
          action = null,
          icon = MaterialIcons.SearchOff,
        )

      // Shown by their own screens instead
      MonteCarlo,
      Formula,
      Custom -> Box(modifier = contentModifier)

      is Loaded ->
        ReportChart(
          modifier = contentModifier.dashboardItem(colors).padding(ChartPadding),
          data = state.data,
          compact = false,
          onAction = { onAction(Action.Chart(it)) },
          zoom = zoom,
        )
    }
    FabSpace(isVisible = (state as? Loaded)?.hasChanges == true)
    BottomSpacing()
  }
}

@PortraitPreview
@Composable
private fun PreviewReportScaffold(
  @PreviewParameter(ReportScaffoldProvider::class) params: ColorParams<ReportState>,
) = PreviewWithColorParams(params) { ReportScaffold(state = this, onAction = {}) }

private class ReportScaffoldProvider :
  ColorParamsProvider<ReportState>(
    "Loaded" to
      ReportState.Loaded(
        type = AgeOfMoney,
        item = DashboardItem(id = WidgetId("preview"), x = 0, y = 0, meta = AgeOfMoneyReportMeta()),
        data = PREVIEW_AGE_OF_MONEY_DATA,
      ),
    "Loading" to Loading,
    "Not found" to NotFound,
  )

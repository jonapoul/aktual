package aktual.budget.reports.ui.montecarlo

import aktual.budget.model.WidgetId
import aktual.budget.reports.ui.report.ReportMenu
import aktual.budget.reports.vm.montecarlo.MonteCarloSection
import aktual.budget.reports.vm.montecarlo.MonteCarloState
import aktual.budget.reports.vm.montecarlo.MonteCarloViewModel
import aktual.budget.reports.vm.montecarlo.previewMonteCarloState
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualCheckableDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BackOrDiscardButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.EditFabs
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureScreen
import aktual.core.ui.LoadingScreen
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch

@Composable
fun MonteCarloReportScreen(
  id: WidgetId,
  back: BackNavigator,
  modifier: Modifier = Modifier,
  viewModel: MonteCarloViewModel = monteCarloViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  var showDiscardDialog by remember { mutableStateOf(false) }
  val hasChanges = (state as? Loaded)?.hasChanges == true
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()

  // A field being edited commits its text when it loses focus, which can land a frame later
  val afterCommit: (() -> Unit) -> Unit = { block ->
    focusManager.clearFocus()
    scope.launch {
      withFrameNanos {}
      block()
    }
  }

  BackHandler(enabled = hasChanges) { showDiscardDialog = true }

  MonteCarloScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      viewModel.onAction(
        action = action,
        afterCommit = afterCommit,
        onNavBack = { if (viewModel.hasUnsavedChanges()) showDiscardDialog = true else back() },
      )
    },
  )

  if (showDiscardDialog) {
    AktualAlertDialog(
      title = Strings.commonDiscardChanges,
      highlight = colors.warningText,
      onDismissRequest = { showDiscardDialog = false },
      buttons = {
        DialogTextButton(
          text = Strings.commonKeepEditing,
          onClick = { showDiscardDialog = false },
        )
        DialogTextButton(
          kind = Destructive,
          text = Strings.commonDiscard,
          onClick = {
            showDiscardDialog = false
            viewModel.reset()
            back()
          },
        )
      },
      content = { Text(Strings.monteCarloDiscardMessage) },
    )
  }
}

@Composable
private fun monteCarloViewModel(id: WidgetId) =
  assistedMetroViewModel<MonteCarloViewModel, MonteCarloViewModel.Factory>(key = id.value) {
    create(id)
  }

@Composable
internal fun MonteCarloScaffold(
  state: MonteCarloState,
  onAction: OnAction<MonteCarloAction>,
  modifier: Modifier = Modifier,
) {
  val focusManager = LocalFocusManager.current
  val scrollState = rememberScrollState()
  val hazeState = rememberHazedTopBarState()
  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = {
          BackOrDiscardButton(
            hasChanges = (state as? Loaded)?.hasChanges == true,
            discardText = Strings.commonDiscard,
            onBack = { onAction(NavBack) },
            onDiscard = { onAction(NavBack) },
          )
        },
        title = {
          Text(
            text =
              (state as? Loaded)?.title?.takeIf { it.isNotEmpty() }
                ?: Strings.reportsChooseTypeMonteCarlo,
          )
        },
        actions = {
          if (state is Loaded) {
            MonteCarloMenu(
              title = state.title.orEmpty(),
              showTodaysMoney = state.showTodaysMoney,
              onAction = onAction,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()
      when (state) {
        Loading -> LoadingScreen()

        NotFound ->
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.reportsNotFound,
            reason = null,
            action = null,
            icon = MaterialIcons.SearchOff,
          )

        is Loaded -> {
          val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
          Column(
            modifier =
              Modifier.hazedTopBarContent(hazeState, innerPadding)
                .verticalScrollWithBar(scrollState, contentPadding)
                .padding(contentPadding)
                // Tapping away from a field ends its edit
                .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }
                .padding(horizontal = Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
          ) {
            MonteCarloConfiguration(state = state, onAction = onAction)
            MonteCarloResults(state = state, onAction = onAction)
            // Room to scroll the results out from under the save button
            VerticalSpacer(FabClearance)
            BottomSpacing()
          }
        }
      }

      Column(modifier = Modifier.align(BottomCenter)) {
        EditFabs(
          saveText = Strings.commonSave,
          discardText = Strings.commonDiscard,
          onSave = { onAction(Save) },
          onDiscard = { onAction(Revert) },
          isSaveVisible = (state as? Loaded)?.hasChanges == true,
          isExpanded = scrollState.isScrollingUp(),
        )
        BottomSpacing()
      }
    }
  }
}

@Composable
private fun MonteCarloMenu(
  title: String,
  showTodaysMoney: Boolean,
  onAction: OnAction<MonteCarloAction>,
  modifier: Modifier = Modifier,
) =
  ReportMenu(
    modifier = modifier,
    name = title,
    onRename = { name -> onAction(MonteCarloAction.Rename(name)) },
    extraItems = { dismiss ->
      AktualCheckableDropdownMenuItem(
        isChecked = showTodaysMoney,
        text = Strings.monteCarloTodaysMoney,
        onCheckedChange = { isChecked ->
          dismiss()
          onAction(MonteCarloAction.SetShowTodaysMoney(isChecked))
        },
      )
    },
  )

@PortraitPreview
@Composable
private fun PreviewMonteCarloScaffold(
  @PreviewParameter(MonteCarloScaffoldProvider::class) params: ColorParams<MonteCarloState>,
) = PreviewWithColorParams(params) { MonteCarloScaffold(state = this, onAction = {}) }

private class MonteCarloScaffoldProvider :
  ColorParamsProvider<MonteCarloState>(
    "Default" to previewMonteCarloState(),
    "Cashflow" to previewMonteCarloState(resultsView = Cashflow),
    "Pots" to previewMonteCarloState(resultsView = Pots),
    "Runs" to previewMonteCarloState(resultsView = Runs),
    "Collapsed" to
      previewMonteCarloState(
        collapsedSections =
          persistentSetOf<MonteCarloSection>(
            Configuration,
            Depletion,
            MonteCarloSection.HowItWorks,
          ),
      ),
    "Loading" to Loading,
  )

// Saving, leaving and collapsing wait for a field being edited to commit first
@Suppress("CyclomaticComplexMethod")
private fun MonteCarloViewModel.onAction(
  action: MonteCarloAction,
  afterCommit: (() -> Unit) -> Unit,
  onNavBack: () -> Unit,
) {
  when (action) {
    NavBack -> afterCommit(onNavBack)
    Save -> afterCommit { save() }
    Revert -> afterCommit { reset() }
    is ToggleSection -> afterCommit { toggleSection(action.section) }
    is Rename -> rename(action.name)
    is Edit -> edit(action.transform)
    AddPot -> addPot()
    is AddInvestmentPhase -> addInvestmentPhase(action.potId)
    AddIncomeStream -> addIncomeStream()
    AddContribution -> addContribution()
    AddLumpSum -> addLumpSum()
    AddSpendingPhase -> addSpendingPhase()
    AddTaxBand -> addTaxBand()
    is SetKeepSurplus -> setKeepSurplus(action.keep)
    is SetShowTodaysMoney -> setShowTodaysMoney(action.show)
    is SetResultsView -> setResultsView(action.view)
    is SetGraphView -> setGraphView(action.view)
    is SetCashflowPercentile -> setCashflowPercentile(action.percentile)
    is SelectRun -> selectRun(action.index)
  }
}

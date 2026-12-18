package aktual.budget.reports.ui.report

import aktual.budget.model.WidgetId
import aktual.budget.model.WidgetType
import aktual.budget.reports.components.ChartInfoSheet
import aktual.budget.reports.components.ChartZoomState
import aktual.budget.reports.components.PREVIEW_CUSTOM_DATA
import aktual.budget.reports.components.info
import aktual.budget.reports.components.rememberChartZoomState
import aktual.budget.reports.components.string
import aktual.budget.reports.vm.report.CustomReportEditorData
import aktual.budget.reports.vm.report.CustomReportState
import aktual.budget.reports.vm.report.CustomReportViewModel
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.TransactionsNavigator
import aktual.core.ui.BackHandler
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FailureScreen
import aktual.core.ui.LoadingScreen
import aktual.core.ui.NoticeBanner
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

// Shows a custom report, and edits its config in a sheet with the chart previewing each change.
// Changes stay after the sheet closes, until reverted or the screen is left
@Composable
internal fun CustomReportScreen(
  id: WidgetId,
  back: BackNavigator,
  toTransactions: TransactionsNavigator,
  viewModel: CustomReportViewModel = customReportViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val editorData by viewModel.editorData.collectAsStateWithLifecycle()
  val takenNames by viewModel.takenNames.collectAsStateWithLifecycle()
  var showDiscard by rememberSaveable { mutableStateOf(false) }
  val loaded = state as? Loaded

  val leave = { if (viewModel.hasUnsavedChanges()) showDiscard = true else back() }
  val drillDown = rememberDrilldown(loaded?.preview, toTransactions)

  BackHandler(enabled = loaded?.hasChanges == true) { leave() }

  CustomReportScaffold(
    state = state,
    editorData = editorData,
    takenNames = takenNames,
    onAction = { action ->
      when (action) {
        ReportEditorAction.Back -> leave()
        ReportEditorAction.StartEditing -> viewModel.startEditing()
        ReportEditorAction.StopEditing -> viewModel.stopEditing()
        ReportEditorAction.Revert -> viewModel.revert()
        ReportEditorAction.Save -> viewModel.save()
        is Edit -> viewModel.edit(action.transform)
        is DrillDown -> drillDown(action.drilldown)
        is Rename -> viewModel.rename(action.name)
      }
    },
  )

  if (showDiscard) {
    DiscardChangesDialog(
      message = Strings.reportsCustomEditorDiscardMessage,
      onDiscard = {
        showDiscard = false
        back()
      },
      onCancel = { showDiscard = false },
    )
  }
}

@Composable
private fun customReportViewModel(id: WidgetId) =
  assistedMetroViewModel<CustomReportViewModel, CustomReportViewModel.Factory>(key = id.value) {
    create(id)
  }

@Composable
internal fun CustomReportScaffold(
  state: CustomReportState,
  onAction: (CustomReportAction) -> Unit,
  modifier: Modifier = Modifier,
  editorData: CustomReportEditorData? = null,
  takenNames: ImmutableSet<String> = persistentSetOf(),
) {
  val loaded = state as? Loaded
  val preview = loaded?.preview
  val zoom = rememberChartZoomState(preview)
  var showInfo by remember { mutableStateOf(false) }

  if (showInfo && preview != null) {
    ChartInfoSheet(info = preview.info(), onDismiss = { showInfo = false })
  }

  val draft = loaded?.draft
  val hasChanges = loaded?.hasChanges == true
  val canSave = loaded?.draft != null && (hasChanges || loaded.isNew)
  if (loaded?.isEditing == true && draft != null) {
    SheetHost(onDismiss = { onAction(ReportEditorAction.StopEditing) }) { host ->
      CustomReportSettings(
        draft = draft,
        preview = preview,
        editorData = editorData,
        onAction = onAction,
        onDismiss = host.dismiss,
      )
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      val name = loaded?.name?.takeUnless { it.isBlank() }
      ReportEditorTopBar(
        title =
          when {
            name != null -> name
            loaded?.isNew == true -> Strings.reportsCustomEditorNew
            else -> WidgetType.Custom.string()
          },
        hasChanges = hasChanges,
        canEdit = loaded?.draft != null,
        preview = preview,
        zoom = zoom,
        onShowInfo = { showInfo = true },
        onAction = onAction,
        menu = {
          if (loaded != null && !loaded.isNew) {
            ReportMenu(
              name = loaded.name,
              takenNames = takenNames,
              onRename = { onAction(CustomReportAction.Rename(it)) },
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()
      val contentModifier = Modifier.padding(innerPadding).fillMaxSize()
      when (state) {
        Loading -> {
          LoadingScreen(contentModifier)
        }
        NotFound -> {
          FailureScreen(
            modifier = contentModifier,
            title = Strings.reportsNotFound,
            reason = null,
            action = null,
            icon = MaterialIcons.SearchOff,
          )
        }
        is Loaded -> {
          CustomReportContent(
            modifier = contentModifier,
            state = state,
            zoom = zoom,
            hasFabs = canSave,
            onAction = onAction,
          )
        }
      }

      ReportEditorFabs(hasChanges = hasChanges, canSave = canSave, onAction = onAction)
    }
  }
}

@Composable
private fun CustomReportContent(
  state: CustomReportState.Loaded,
  zoom: ChartZoomState,
  hasFabs: Boolean,
  onAction: (CustomReportAction) -> Unit,
  modifier: Modifier = Modifier,
) =
  ReportEditorContent(
    modifier = modifier,
    preview = state.preview,
    zoom = zoom,
    hasFabs = hasFabs,
    onChartAction = { action ->
      if (action is DrillDown) onAction(CustomReportAction.DrillDown(action.drilldown))
    },
  ) {
    if (state.draft == null) {
      NoticeBanner(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.Large),
        text = Strings.reportsCustomEditorUnreadable,
      )
    }
  }

@PortraitPreview
@Composable
private fun PreviewCustomReportScaffold(
  @PreviewParameter(CustomReportProvider::class) params: ColorParams<CustomReportState>,
) = PreviewWithColorParams(params) { CustomReportScaffold(state = this, onAction = {}) }

private class CustomReportProvider :
  ColorParamsProvider<CustomReportState>(
    "Viewing" to
      CustomReportState.Loaded(
        name = PREVIEW_CUSTOM_DATA.title,
        draft = PREVIEW_CUSTOM_DATA.config,
        preview = PREVIEW_CUSTOM_DATA,
        isEditing = false,
        hasChanges = false,
      ),
    "Editing" to
      CustomReportState.Loaded(
        name = PREVIEW_CUSTOM_DATA.title,
        draft = PREVIEW_CUSTOM_DATA.config,
        preview = PREVIEW_CUSTOM_DATA,
        isEditing = true,
        hasChanges = true,
      ),
    "Loading" to Loading,
    "Not found" to NotFound,
  )

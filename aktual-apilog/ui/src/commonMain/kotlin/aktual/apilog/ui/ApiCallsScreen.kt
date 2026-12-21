package aktual.apilog.ui

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import aktual.apilog.vm.ApiCallFilters
import aktual.apilog.vm.ApiCallItem
import aktual.apilog.vm.ApiCallsState
import aktual.apilog.vm.ApiCallsViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheckCircle1
import aktual.core.icons.InformationOutline
import aktual.core.icons.Reports
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Save
import aktual.core.icons.material.Share
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.nav.ApiCallNavigator
import aktual.core.nav.ApiStatsNavigator
import aktual.core.nav.BackNavigator
import aktual.core.nav.DiagnosticsSettingsNavigator
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardColumn
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ConfirmSheet
import aktual.core.ui.Dimens
import aktual.core.ui.ExportFile
import aktual.core.ui.ExportTargetRow
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowShape
import aktual.core.ui.SearchField
import aktual.core.ui.SearchMessage
import aktual.core.ui.SheetPage
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.normalButton
import aktual.core.ui.rememberFileExportHandler
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime

@Composable
fun ApiCallsScreen(
  back: BackNavigator,
  toSettings: DiagnosticsSettingsNavigator,
  toCall: ApiCallNavigator,
  toStats: ApiStatsNavigator,
  initialFilters: ApiCallFilters = ApiCallFilters(),
  viewModel: ApiCallsViewModel =
    assistedMetroViewModel<ApiCallsViewModel, ApiCallsViewModel.Factory>(
      key = initialFilters.toString(),
      createViewModel = { create(initialFilters) },
    ),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  val handler =
    rememberFileExportHandler(mimeType = "application/json", saveTitle = Strings.commonSaveToFile)
  val export = { send: (ExportFile) -> Unit ->
    scope.launch {
      val har = viewModel.exportHar()
      send(
        ExportFile(
          fileName = "aktual-api-calls.har",
          write = { output -> output.write(har.encodeToByteArray()) },
        ),
      )
    }
  }

  ApiCallsScaffold(
    state = state,
    canShare = handler.canShare,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        OpenSettings -> toSettings()
        OpenStats -> toStats()
        ShareAll -> export(handler::share)
        SaveAll -> export(handler::save)
        DeleteAll -> viewModel.deleteAll()
        is Open -> toCall(action.id.value)
        is Search -> viewModel.search(action.query)
        is ToggleClient -> viewModel.toggle(action.client)
        is ToggleOutcome -> viewModel.toggle(action.outcome)
      }
    },
  )
}

@Composable
internal fun ApiCallsScaffold(
  state: ApiCallsState,
  canShare: Boolean,
  onAction: OnAction<ApiCallsAction>,
  modifier: Modifier = Modifier,
) {
  var showDeleteAll by remember { mutableStateOf(false) }
  var showExport by remember { mutableStateOf(false) }
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.apiCallsToolbar, maxLines = 1, overflow = Ellipsis) },
        actions = {
          if (state is Loaded && state.totalCount > 0) {
            AktualIconButton(
              imageVector = AktualIcons.Reports,
              contentDescription = Strings.apiStatsOpen,
              onClick = { onAction(OpenStats) },
            )
            AktualIconButton(
              imageVector = MaterialIcons.Share,
              contentDescription = Strings.commonExport,
              onClick = { showExport = true },
            )
          }
        },
      )
    },
    bottomBar = {
      if (state is Loaded && state.totalCount > 0) {
        Column(modifier = Modifier.fillMaxWidth().background(colors.cardBackground)) {
          AktualButton(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = Dimens.Large, vertical = Dimens.VeryLarge),
            text = Strings.commonDeleteAll,
            kind = Destructive,
            onClick = { showDeleteAll = true },
          )
          BottomSpacing()
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      WavyBackground()
      Box(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        when (state) {
          Loading -> Unit
          is Loaded ->
            if (state.totalCount == 0) {
              EmptyApiCalls(state.isRecording, onAction)
            } else {
              ApiCallsList(
                state = state,
                listState = listState,
                contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
                onAction = onAction,
              )
            }
        }
      }
    }
  }

  if (showExport) {
    ApiCallsExportSheet(
      canShare = canShare,
      onAction = { action ->
        onAction(action)
        showExport = false
      },
      onDismiss = { showExport = false },
    )
  }

  if (showDeleteAll) {
    ConfirmSheet(
      title = Strings.apiCallsDeleteAllTitle,
      message = Strings.apiCallsDeleteAllMessage,
      confirmText = Strings.commonDelete,
      onConfirm = { onAction(DeleteAll) },
      onDismiss = { showDeleteAll = false },
    )
  }
}

@Composable
private fun ApiCallsExportSheet(
  canShare: Boolean,
  onAction: OnAction<ApiCallsAction>,
  onDismiss: () -> Unit,
) {
  AktualModalBottomSheet(onDismissRequest = onDismiss) {
    SheetPage(title = Strings.apiCallsExportTitle) {
      Column(verticalArrangement = spacedBy(Dimens.Medium)) {
        Text(
          text = Strings.apiCallsExportMessage,
          style = typography.bodyMedium,
          color = colors.textSecondary,
        )
        if (canShare) {
          ExportTargetRow(
            icon = MaterialIcons.Share,
            text = Strings.commonShare,
            onClick = { onAction(ShareAll) },
          )
        }
        ExportTargetRow(
          icon = MaterialIcons.Save,
          text = Strings.commonSaveToFile,
          onClick = { onAction(SaveAll) },
        )
      }
    }
  }
}

@Composable
private fun EmptyApiCalls(isRecording: Boolean, onAction: OnAction<ApiCallsAction>) =
  Column(
    modifier = Modifier.fillMaxSize().padding(Dimens.Large),
    verticalArrangement = spacedBy(Dimens.Large, CenterVertically),
    horizontalAlignment = CenterHorizontally,
  ) {
    if (isRecording) {
      SearchMessage(text = Strings.apiCallsEmpty, icon = AktualIcons.CheckCircle1)
    } else {
      SearchMessage(
        modifier = Modifier.weight(1f, fill = false),
        text = Strings.apiCallsEmptyOff,
        icon = AktualIcons.InformationOutline,
      )
      AktualButton(text = Strings.apiCallsOpenSettings, onClick = { onAction(OpenSettings) })
    }
  }

@Composable
private fun ApiCallsList(
  state: ApiCallsState.Loaded,
  listState: LazyListState,
  contentPadding: androidx.compose.foundation.layout.PaddingValues,
  onAction: OnAction<ApiCallsAction>,
) {
  LimitedWidthBox(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) { padding ->
    LazyColumn(
      modifier =
        Modifier.fillMaxSize()
          .padding(horizontal = Dimens.Large)
          .scrollbar(listState, contentPadding),
      state = listState,
      contentPadding = padding,
      verticalArrangement = spacedBy(Dimens.Medium),
    ) {
      item { ApiCallsSummary(state.totalCount, Modifier.padding(top = Dimens.Huge)) }

      if (!state.isRecording) {
        item {
          NoticeBanner(
            text = Strings.apiCallsRecordingOff,
            onClick = { onAction(OpenSettings) },
          )
        }
      }

      item {
        SearchField(
          initialQuery = state.filters.query,
          placeholder = Strings.apiCallsSearch,
          onQueryChange = { onAction(Search(it)) },
          focusOnOpen = false,
        )
      }

      item { ApiCallFilterChips(state.filters, onAction) }

      if (state.calls.isEmpty()) {
        item { SearchMessage(text = Strings.apiCallsNoMatches) }
      }

      items(state.calls, key = { it.id.value }) { call ->
        ApiCallRow(call, onClick = { onAction(Open(call.id)) }, Modifier.animateItem())
      }
    }
  }
}

@Composable
private fun ApiCallsSummary(count: Int, modifier: Modifier = Modifier) =
  CardColumn(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    Text(
      text = Strings.commonStoredOnDevice,
      style = typography.labelMedium,
      color = colors.textSecondary,
    )
    Text(text = Plurals.apiCallsSummaryCount(count, count), style = typography.headlineMedium)
    Text(
      text = Strings.apiCallsSummaryRetention,
      style = typography.labelMedium,
      color = colors.textTertiary,
    )
  }

@Composable
private fun ApiCallFilterChips(filters: ApiCallFilters, onAction: OnAction<ApiCallsAction>) =
  AnimatedFlowRow(modifier = Modifier.fillMaxWidth()) {
    for (client in ApiClient.entries) {
      item(key = client) {
        Chip(
          text = client.label(),
          colors = ChipDefaults.selectableColors(isSelected = client in filters.clients),
          onClick = { onAction(ToggleClient(client)) },
        )
      }
    }
    for (outcome in ApiCallOutcome.entries) {
      item(key = outcome) {
        Chip(
          text = outcome.label(),
          colors = ChipDefaults.selectableColors(isSelected = outcome in filters.outcomes),
          onClick = { onAction(ToggleOutcome(outcome)) },
        )
      }
    }
  }

@Composable
private fun ApiCallRow(call: ApiCallItem, onClick: () -> Unit, modifier: Modifier = Modifier) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .normalButton(colors, RowShape)
        .clickable(onClick = onClick)
        .padding(horizontal = Dimens.VeryLarge, vertical = Dimens.Large),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.Large),
  ) {
    Chip(
      text = call.statusCode?.toString() ?: Strings.commonFailed,
      colors = call.outcome.chipColors(),
      size = Small,
      textStyle = typography.labelMedium.tabular(),
    )

    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      Text(
        text = "${call.method} ${call.endpoint}",
        style = typography.bodyMedium,
        color = colors.tableText,
        maxLines = 2,
        overflow = Ellipsis,
      )
      Row(horizontalArrangement = spacedBy(Dimens.Large)) {
        Text(
          text = call.client.label(),
          style = typography.labelSmall,
          color = colors.textSecondary,
        )
        Text(
          text = call.duration.label(),
          style = typography.labelSmall.tabular(),
          color = colors.textTertiary,
        )
        Text(
          text = call.time.label(),
          style = typography.labelSmall.tabular(),
          color = colors.textTertiary,
        )
      }
    }
  }

@PortraitPreview
@Composable
private fun PreviewApiCalls(
  @PreviewParameter(ApiCallsProvider::class) params: ColorParams<ApiCallsState>,
) =
  PreviewWithColorParams(params) { ApiCallsScaffold(state = this, canShare = true, onAction = {}) }

private val PreviewCall =
  ApiCallItem(
    id = ApiCallId(1),
    client = Actual,
    method = "POST",
    endpoint = "/sync/sync",
    time = LocalDateTime(2026, 12, 20, 14, 30, 12),
    duration = 184.milliseconds,
    outcome = Success,
    statusCode = 200,
  )

private class ApiCallsProvider :
  ColorParamsProvider<ApiCallsState>(
    "Loaded" to
      ApiCallsState.Loaded(
        calls =
          persistentListOf(
            PreviewCall,
            PreviewCall.copy(
              id = ApiCallId(2),
              method = "GET",
              endpoint = "/sync/get-user-file-info",
              outcome = HttpError,
              statusCode = 404,
            ),
            PreviewCall.copy(
              id = ApiCallId(3),
              client = GitHub,
              method = "GET",
              endpoint = "/repos/jonapoul/aktual/releases/latest",
              duration = 2_340.milliseconds,
              outcome = Failure,
              statusCode = null,
            ),
          ),
        totalCount = 3,
        isRecording = false,
        filters = ApiCallFilters(outcomes = persistentSetOf(Success)),
      ),
    "Empty, recording off" to
      ApiCallsState.Loaded(
        calls = persistentListOf(),
        totalCount = 0,
        isRecording = false,
        filters = ApiCallFilters(),
      ),
  )

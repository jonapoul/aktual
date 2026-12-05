package aktual.about.ui.storage

import aktual.about.vm.BudgetStorageItem
import aktual.about.vm.ManageStorageState
import aktual.about.vm.ManageStorageViewModel
import aktual.about.vm.StorageDialog
import aktual.about.vm.StorageNavEvent
import aktual.budget.model.BudgetId
import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.model.bytes
import aktual.core.model.percent
import aktual.core.nav.BackNavigator
import aktual.core.nav.LogsNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.LoadingScreen
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.TabletPreview
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isCompactWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.transparentTopAppBarColors
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
fun ManageStorageScreen(
  navBack: BackNavigator,
  toLogs: LogsNavigator?,
  onStorageNavEvent: (StorageNavEvent) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: ManageStorageViewModel = metroViewModel<ManageStorageViewModel>(),
) {
  LaunchedEffect(viewModel) { viewModel.navigationEvents.collect(onStorageNavEvent) }

  val state by viewModel.state.collectAsStateWithLifecycle()

  ManageStorageScaffold(
    state = state,
    canOpenLogs = toLogs != null,
    modifier = modifier,
    onAction = { action ->
      when (action) {
        NavBack -> navBack()
        Reload -> viewModel.reload()
        OpenLogs -> toLogs?.invoke()
        RequestClearAllFiles -> viewModel.showDialog(StorageDialog.ConfirmClearAllFiles)
        is RequestClearBudget ->
          viewModel.showDialog(StorageDialog.ConfirmClearBudget(action.id, action.name))
        RequestClearCache -> viewModel.showDialog(StorageDialog.ConfirmClearCache)
        RequestClearLogs -> viewModel.showDialog(StorageDialog.ConfirmClearLogs)
        RequestClearPreferences -> viewModel.showDialog(StorageDialog.ConfirmClearPreferences)
        ConfirmClearAllFiles -> viewModel.clearAllFiles()
        is ConfirmClearBudget -> viewModel.clearBudget(action.id)
        ConfirmClearCache -> viewModel.clearCache()
        ConfirmClearLogs -> viewModel.clearLogs()
        ConfirmClearPreferences -> viewModel.clearPreferences()
        DismissDialog -> viewModel.dismissDialog()
      }
    },
  )
}

@Composable
private fun ManageStorageScaffold(
  state: ManageStorageState,
  canOpenLogs: Boolean,
  onAction: OnAction<ManageStorageAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(Strings.storageToolbar) },
        actions = { MoreMenu(onAction) },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      PullToRefreshBox(
        modifier = Modifier.fillMaxSize().hazedTopBarContent(hazeState, innerPadding),
        onRefresh = { onAction(Reload) },
        isRefreshing = state is Loading,
      ) {
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        when (state) {
          Loading -> LoadingScreen(Modifier.padding(contentPadding))

          is Loaded -> {
            ManageStorageContent(state, contentPadding, listState, canOpenLogs, onAction)
            StorageDialogs(state.dialog, onAction)
          }
        }
      }
    }
  }
}

@Composable
private fun MoreMenu(onAction: OnAction<ManageStorageAction>) {
  var showMenu by remember { mutableStateOf(false) }

  Box {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.storageMenu,
      onClick = { showMenu = true },
    )

    AktualDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
      AktualDropdownMenuItem(
        text = Strings.storageClearAllFiles,
        leadingIcon = AktualIcons.Trash,
        color = colors.errorText,
        onClick = {
          showMenu = false
          onAction(RequestClearAllFiles)
        },
      )
    }
  }
}

@Composable
private fun ManageStorageContent(
  state: ManageStorageState.Loaded,
  contentPadding: PaddingValues,
  listState: LazyListState,
  canOpenLogs: Boolean,
  onAction: OnAction<ManageStorageAction>,
) {
  val storageColors = rememberStorageColors(budgetCount = state.budgets.size)
  val slices = rememberSlices(state, storageColors)
  val layoutDirection = LocalLayoutDirection.current
  val sidePadding =
    Modifier.padding(
      start = contentPadding.calculateStartPadding(layoutDirection) + Dimens.Large,
      end = contentPadding.calculateEndPadding(layoutDirection) + Dimens.Large,
    )
  val listPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())

  if (isCompactWidth()) {
    val headerState = rememberCollapsingHeaderState()
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(top = contentPadding.calculateTopPadding())
          .nestedScroll(headerState.connection),
    ) {
      StorageHeader(state = state, slices = slices, fraction = { headerState.fraction })
      StorageList(
        modifier = sidePadding.weight(1f),
        state = state,
        storageColors = storageColors,
        listState = listState,
        canOpenLogs = canOpenLogs,
        onAction = onAction,
        contentPadding = listPadding,
      )
    }
  } else {
    Row(
      modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
      horizontalArrangement = spacedBy(16.dp),
    ) {
      StorageHeader(
        modifier = Modifier.weight(1f).padding(top = Dimens.Huge),
        state = state,
        slices = slices,
        fraction = { 0f },
      )
      StorageList(
        modifier = sidePadding.weight(1f),
        state = state,
        storageColors = storageColors,
        listState = listState,
        canOpenLogs = canOpenLogs,
        onAction = onAction,
        contentPadding = listPadding,
      )
    }
  }
}

@Composable
private fun StorageDialogs(dialog: StorageDialog, onAction: OnAction<ManageStorageAction>) {
  when (dialog) {
    None -> {}

    StorageDialog.ConfirmClearAllFiles ->
      ConfirmDialog(
        title = Strings.storageClearAllFilesTitle,
        message = Strings.storageClearAllFilesMessage,
        confirmText = Strings.storageConfirmDelete,
        onConfirm = { onAction(ConfirmClearAllFiles) },
        onAction = onAction,
      )

    is StorageDialog.ConfirmClearBudget ->
      ConfirmDialog(
        title = Strings.storageClearBudgetTitle(dialog.name),
        message = Strings.storageClearBudgetMessage,
        confirmText = Strings.storageConfirmDelete,
        onConfirm = { onAction(ConfirmClearBudget(dialog.id)) },
        onAction = onAction,
      )

    StorageDialog.ConfirmClearCache ->
      ConfirmDialog(
        title = Strings.storageClearCacheTitle,
        message = Strings.storageClearCacheMessage,
        confirmText = Strings.storageConfirmClear,
        onConfirm = { onAction(ConfirmClearCache) },
        onAction = onAction,
      )

    StorageDialog.ConfirmClearLogs ->
      ConfirmDialog(
        title = Strings.storageClearLogsTitle,
        message = Strings.storageClearLogsMessage,
        confirmText = Strings.storageConfirmClear,
        onConfirm = { onAction(ConfirmClearLogs) },
        onAction = onAction,
      )

    StorageDialog.ConfirmClearPreferences ->
      ConfirmDialog(
        title = Strings.storageClearPrefsTitle,
        message = Strings.storageClearPrefsMessage,
        confirmText = Strings.storageConfirmClear,
        onConfirm = { onAction(ConfirmClearPreferences) },
        onAction = onAction,
      )
  }
}

@Composable
private fun ConfirmDialog(
  title: String,
  message: String,
  confirmText: String,
  onConfirm: () -> Unit,
  onAction: OnAction<ManageStorageAction>,
) =
  AktualAlertDialog(
    title = title,
    onDismissRequest = { onAction(DismissDialog) },
    buttons = {
      DialogTextButton(text = Strings.storageCancel, onClick = { onAction(DismissDialog) })
      DialogTextButton(kind = Destructive, text = confirmText, onClick = onConfirm)
    },
  ) {
    Text(message)
  }

private val PreviewLoadedState =
  ManageStorageState.Loaded(
    totalSize = 52_428_800L.bytes,
    percentTotalStorage = 34.percent,
    budgets =
      persistentListOf(
        BudgetStorageItem(id = BudgetId("1"), name = "Personal Budget", size = 31_457_280L.bytes),
        BudgetStorageItem(id = BudgetId("2"), name = "Business", size = 10_485_760L.bytes),
        BudgetStorageItem(id = BudgetId("3"), name = "Savings Tracker", size = 5_242_880L.bytes),
      ),
    cacheSize = 3_145_728L.bytes,
    logsSize = 1_048_576L.bytes,
    preferencesSize = 4_096L.bytes,
    otherSize = 2_093_056L.bytes,
  )

private class StoragePreviewParams :
  ColorParamsProvider<ManageStorageState>(
    PreviewLoadedState,
    ManageStorageState.Loading,
    PreviewLoadedState.copy(budgets = persistentListOf(), cacheSize = 0L.bytes),
    PreviewLoadedState.copy(dialog = StorageDialog.ConfirmClearAllFiles),
  )

@PortraitPreview
@TabletPreview
@Composable
private fun PreviewManageStorage(
  @PreviewParameter(StoragePreviewParams::class) params: ColorParams<ManageStorageState>,
) {
  PreviewWithColorParams(params) {
    ManageStorageScaffold(
      state = this,
      canOpenLogs = true,
      onAction = {},
      modifier = Modifier.fillMaxSize(),
    )
  }
}

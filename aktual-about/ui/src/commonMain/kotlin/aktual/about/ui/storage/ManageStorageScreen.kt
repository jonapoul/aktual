package aktual.about.ui.storage

import aktual.about.vm.BudgetStorageItem
import aktual.about.vm.ManageStorageState
import aktual.about.vm.ManageStorageViewModel
import aktual.about.vm.StorageNavEvent
import aktual.about.vm.StorageSheet
import aktual.budget.model.BudgetId
import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.model.bytes
import aktual.core.model.percent
import aktual.core.nav.BackNavigator
import aktual.core.nav.LogsNavigator
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ConfirmSheet
import aktual.core.ui.Dimens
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
import aktual.core.ui.topBarHazeOffset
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableList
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

  // Loads on first show, and picks up files deleted on other screens, like the logs list
  LifecycleResumeEffect(viewModel) {
    viewModel.reload()
    onPauseOrDispose {}
  }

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
        RequestClearAllFiles -> viewModel.showSheet(StorageSheet.ConfirmClearAllFiles)
        is RequestClearBudget ->
          viewModel.showSheet(StorageSheet.ConfirmClearBudget(action.id, action.name))
        RequestClearCache -> viewModel.showSheet(StorageSheet.ConfirmClearCache)
        RequestClearLogs -> viewModel.showSheet(StorageSheet.ConfirmClearLogs)
        RequestClearApiLog -> viewModel.showSheet(StorageSheet.ConfirmClearApiLog)
        RequestClearPreferences -> viewModel.showSheet(StorageSheet.ConfirmClearPreferences)
        ConfirmClearAllFiles -> viewModel.clearAllFiles()
        is ConfirmClearBudget -> viewModel.clearBudget(action.id)
        ConfirmClearCache -> viewModel.clearCache()
        ConfirmClearLogs -> viewModel.clearLogs()
        ConfirmClearApiLog -> viewModel.clearApiLog()
        ConfirmClearPreferences -> viewModel.clearPreferences()
        DismissSheet -> viewModel.dismissSheet()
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
  val headerState = rememberCollapsingHeaderState()
  val isCompact = isCompactWidth()
  val loaded = state as? Loaded
  val storageColors = rememberStorageColors(budgetCount = loaded?.budgets?.size ?: 0)
  val slices = loaded?.let { rememberSlices(it, storageColors) }

  Scaffold(
    modifier = modifier,
    topBar = {
      // On phones the donut sits in the top bar, so the list scrolls behind both with one haze.
      // It fades in as the donut starts to shrink.
      Column(
        modifier =
          Modifier.hazedTopBar(
            hazeState,
            scrollOffset = {
              val headerOffset = if (isCompact && loaded != null) headerState.offsetPx else 0f
              headerOffset + listState.topBarHazeOffset()
            },
            scrollable = { listState },
          ),
      ) {
        AktualTopAppBar(
          scrollBehavior = hazeState.scrollBehavior,
          navigationIcon = { NavBackIconButton { onAction(NavBack) } },
          title = { Text(Strings.storageToolbar) },
          actions = { MoreMenu(onAction) },
        )

        if (isCompact && loaded != null && slices != null) {
          StorageHeader(state = loaded, slices = slices, fraction = { headerState.fraction })
        }
      }
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      PullToRefreshBox(
        modifier = Modifier.fillMaxSize().hazedTopBarContent(hazeState, innerPadding),
        onRefresh = { onAction(Reload) },
        // The shimmer shows the first load, and reloads keep the old content until they finish
        isRefreshing = false,
      ) {
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        when (state) {
          Loading -> ManageStorageShimmer(contentPadding)

          is Loaded -> {
            ManageStorageContent(
              state = state,
              storageColors = storageColors,
              slices = slices ?: persistentListOf(),
              headerState = headerState,
              contentPadding = contentPadding,
              listState = listState,
              canOpenLogs = canOpenLogs,
              onAction = onAction,
            )
            StorageSheets(state.sheet, onAction)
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
      contentDescription = Strings.commonMoreOptions,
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

/**
 * Keep in sync with [ManageStorageShimmer]. On phones the header is in the scaffold's top bar, so
 * only the list is here.
 */
@Composable
private fun ManageStorageContent(
  state: ManageStorageState.Loaded,
  storageColors: StorageColors,
  slices: ImmutableList<PieSlice>,
  headerState: CollapsingHeaderState,
  contentPadding: PaddingValues,
  listState: LazyListState,
  canOpenLogs: Boolean,
  onAction: OnAction<ManageStorageAction>,
) {
  val listModifier = contentPadding.sidePadding()
  val listPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())

  if (isCompactWidth()) {
    StorageList(
      modifier = listModifier.fillMaxSize().nestedScroll(headerState.connection),
      state = state,
      storageColors = storageColors,
      listState = listState,
      canOpenLogs = canOpenLogs,
      onAction = onAction,
      contentPadding = contentPadding.vertical(),
    )
  } else {
    Row(
      modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
      horizontalArrangement = spacedBy(WideGap),
    ) {
      StorageHeader(
        modifier = Modifier.weight(1f).padding(top = Dimens.Huge),
        state = state,
        slices = slices,
        fraction = { 0f },
      )
      StorageList(
        modifier = listModifier.weight(1f),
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

/** Keep in sync with [ManageStorageContent] */
@Composable
private fun ManageStorageShimmer(contentPadding: PaddingValues) {
  val shimmer = rememberShimmer(Window)
  val listModifier =
    contentPadding.sidePadding().padding(bottom = contentPadding.calculateBottomPadding())

  if (isCompactWidth()) {
    Column(modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
      ShimmerStorageHeader(shimmer)
      ShimmerStorageList(shimmer, listModifier.weight(1f))
    }
  } else {
    Row(
      modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
      horizontalArrangement = spacedBy(WideGap),
    ) {
      ShimmerStorageHeader(shimmer, Modifier.weight(1f).padding(top = Dimens.Huge))
      ShimmerStorageList(shimmer, listModifier.weight(1f))
    }
  }
}

private fun PaddingValues.vertical(): PaddingValues =
  PaddingValues(top = calculateTopPadding(), bottom = calculateBottomPadding())

@Composable
@ReadOnlyComposable
private fun PaddingValues.sidePadding(): Modifier {
  val layoutDirection = LocalLayoutDirection.current
  return Modifier.padding(
    start = calculateStartPadding(layoutDirection) + Dimens.Large,
    end = calculateEndPadding(layoutDirection) + Dimens.Large,
  )
}

private val WideGap = Dimens.Huge

@Composable
private fun StorageSheets(sheet: StorageSheet, onAction: OnAction<ManageStorageAction>) {
  when (sheet) {
    None -> {}

    StorageSheet.ConfirmClearAllFiles ->
      ConfirmSheet(
        title = Strings.storageClearAllFilesTitle,
        message = Strings.storageClearAllFilesMessage,
        confirmText = Strings.commonDelete,
        onConfirm = { onAction(ConfirmClearAllFiles) },
        onDismiss = { onAction(DismissSheet) },
      )

    is StorageSheet.ConfirmClearBudget ->
      ConfirmSheet(
        title = Strings.commonDeleteTitle(sheet.name),
        message = Strings.storageClearBudgetMessage,
        confirmText = Strings.commonDelete,
        onConfirm = { onAction(ConfirmClearBudget(sheet.id)) },
        onDismiss = { onAction(DismissSheet) },
      )

    StorageSheet.ConfirmClearCache ->
      ConfirmSheet(
        title = Strings.storageClearCacheTitle,
        message = Strings.storageClearCacheMessage,
        confirmText = Strings.commonClear,
        onConfirm = { onAction(ConfirmClearCache) },
        onDismiss = { onAction(DismissSheet) },
      )

    StorageSheet.ConfirmClearLogs ->
      ConfirmSheet(
        title = Strings.storageClearLogsTitle,
        message = Strings.storageClearLogsMessage,
        confirmText = Strings.commonClear,
        onConfirm = { onAction(ConfirmClearLogs) },
        onDismiss = { onAction(DismissSheet) },
      )

    StorageSheet.ConfirmClearApiLog ->
      ConfirmSheet(
        title = Strings.storageClearApiCallsTitle,
        message = Strings.storageClearApiCallsMessage,
        confirmText = Strings.commonClear,
        onConfirm = { onAction(ConfirmClearApiLog) },
        onDismiss = { onAction(DismissSheet) },
      )

    StorageSheet.ConfirmClearPreferences ->
      ConfirmSheet(
        title = Strings.storageClearPrefsTitle,
        message = Strings.storageClearPrefsMessage,
        confirmText = Strings.commonClear,
        onConfirm = { onAction(ConfirmClearPreferences) },
        onDismiss = { onAction(DismissSheet) },
      )
  }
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
    apiLogSize = 2_621_440L.bytes,
    preferencesSize = 4_096L.bytes,
    otherSize = 2_093_056L.bytes,
  )

private class StoragePreviewParams :
  ColorParamsProvider<ManageStorageState>(
    "Loaded" to PreviewLoadedState,
    "Loading" to Loading,
    "Empty" to PreviewLoadedState.copy(budgets = persistentListOf(), cacheSize = 0L.bytes),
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

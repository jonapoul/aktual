package aktual.budget.reports.ui.dashboard

import aktual.budget.model.CustomReportId
import aktual.budget.model.DashboardPageId
import aktual.budget.model.DashboardView
import aktual.budget.model.WidgetId
import aktual.budget.reports.components.PREVIEW_CASH_FLOW_DATA
import aktual.budget.reports.components.ShimmerDashboardItem
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.Action.Reorder
import aktual.budget.reports.ui.Action.SetQuery
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.budget.reports.vm.dashboard.ReportsDashboardViewModel
import aktual.budget.reports.vm.dashboard.dashboardGrid
import aktual.budget.reports.vm.search.SearchReportsState
import aktual.budget.reports.vm.search.SearchReportsState.Results
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Reports
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.CreateReportNavigator
import aktual.core.nav.ReportNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BackOrDiscardButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CollapsingTopBarBehavior
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.EditFabs
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.HazedTopBarState
import aktual.core.ui.HideKeyboardOnScroll
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ScrollToTopOnNewQuery
import aktual.core.ui.SearchCornerFabs
import aktual.core.ui.TabletPreview
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isCompactWidth
import aktual.core.ui.isScrollingUp
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.showNoticeSnackbar
import aktual.core.ui.topBarHazeOffset
import aktual.core.ui.verticalScrollWithBar
import aktual.core.ui.wiggle
import androidx.compose.animation.animateBounds
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.flowOf

@Composable
fun ReportsDashboardScreen(
  back: BackNavigator,
  toReport: ReportNavigator,
  toCreateReport: CreateReportNavigator,
  viewModel: ReportsDashboardViewModel = metroViewModel(),
) {
  val pages by viewModel.allPages.collectAsStateWithLifecycle()
  val content by viewModel.content.collectAsStateWithLifecycle()
  val pinnedIds by viewModel.pinnedIds.collectAsStateWithLifecycle()
  val canPin by viewModel.canPin.collectAsStateWithLifecycle()
  val customReportNames by viewModel.customReportNames.collectAsStateWithLifecycle()
  val query by viewModel.query.collectAsStateWithLifecycle()
  val searchState by viewModel.searchState.collectAsStateWithLifecycle()
  val view by viewModel.view.collectAsStateWithLifecycle()
  var isSearching by rememberSaveable { mutableStateOf(false) }
  val snackbars = LocalSnackbars.current
  val pinnedMessage = Strings.reportsDashboardPinned

  LaunchedEffect(viewModel) { viewModel.createReportEvents.collect(toCreateReport::invoke) }

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      snackbars.show { showEvent(event, onUndo = viewModel::undoDelete) }
    }
  }

  fun pin(id: WidgetId) {
    viewModel.pinReport(id)
    snackbars.show(key = PINNED_SNACKBAR) { showNoticeSnackbar(pinnedMessage) }
  }

  ReportsDashboardScaffold(
    pages = pages,
    selectedPage = content.page,
    items = content.items,
    pinnedIds = pinnedIds,
    canPin = canPin,
    customReportNames = customReportNames,
    isSearching = isSearching,
    query = query,
    searchState = searchState,
    view = view,
    onViewChange = viewModel::setView,
    observer = viewModel::observeChartData,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        is OpenItem -> toReport(action.id)
        is Rename -> viewModel.renameReport(action.item, action.name)
        is SetNumberSize -> viewModel.setNumberSize(action.id, action.mode)
        is Delete -> viewModel.deleteReport(action.id)
        is DeleteSavedReport -> viewModel.deleteSavedReport(action.item)
        is Pin -> pin(action.id)
        is Unpin -> viewModel.unpinReport(action.id)
        // Chart and settings actions are only reachable from the report screen
        is Chart,
        is EditSettings,
        SaveSettings,
        RevertSettings -> Unit
        CreateNewReport -> viewModel.createReport()
        OpenSearch -> isSearching = true
        CloseSearch -> {
          isSearching = false
          viewModel.setQuery("")
        }
        is SetQuery -> viewModel.setQuery(action.query)
        is SelectPage -> viewModel.selectPage(action.id)
        is CreatePage -> viewModel.createPage(action.name)
        is RenamePage -> viewModel.renamePage(action.id, action.name)
        is DeletePage -> viewModel.deletePage(action.id)
        is Reorder -> viewModel.reorderReports(action.order)
      }
    },
  )
}

@Composable
internal fun ReportsDashboardScaffold(
  pages: ImmutableList<DashboardPage>,
  selectedPage: DashboardPage?,
  items: ImmutableList<DashboardItem>?,
  pinnedIds: ImmutableSet<WidgetId>,
  canPin: Boolean,
  observer: DashboardItemObserver,
  onAction: OnAction<Action>,
  customReportNames: ImmutableMap<CustomReportId, String> = persistentMapOf(),
  isSearching: Boolean = false,
  query: String = "",
  searchState: SearchReportsState = NoQuery,
  canShowGrid: Boolean = !isCompactWidth(),
  view: DashboardView = Grid,
  onViewChange: (DashboardView) -> Unit = {},
) {
  val isGrid = canShowGrid && view == Grid
  val hazeState = rememberHazedTopBarState()
  val listState = rememberPageListState(selectedPage?.id)
  val gridState = rememberPageScrollState(selectedPage?.id)
  val searchListState = rememberLazyListState()
  val showResults = isSearching && searchState !is NoQuery
  val reorder = rememberReorderState(listState, items)

  HideKeyboardWhileSearching(isSearching, isGrid, gridState, listState, searchListState)
  ScrollToTopOnNewQuery(searchListState, (searchState as? Results)?.query)
  var showSavePrompt by rememberSaveable { mutableStateOf(false) }

  fun save() {
    reorder.finishEditing()?.let { order -> onAction(Reorder(order)) }
  }

  fun stopEditing() {
    if (reorder.hasChanges) showSavePrompt = true else reorder.discard()
  }

  BackHandler(enabled = reorder.isEditing) { stopEditing() }

  Scaffold(
    modifier = Modifier.fillMaxSize().imePadding(),
    topBar = {
      DashboardTopBar(
        modifier = Modifier.hazedTopBar(hazeState, showResults, isGrid, gridState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        pages = pages,
        selectedPage = selectedPage,
        canReorder = items.orEmpty().size > 1,
        reorder = reorder,
        onStopEditing = ::stopEditing,
        onAction = onAction,
        view = view.takeIf { canShowGrid },
        onViewChange = onViewChange,
      )
    },
  ) { innerPadding ->
    Box {
      PageBackground()
      CompositionLocalProvider(
        LocalCanPinReports provides canPin,
        LocalCustomReportNames provides customReportNames,
        LocalMatchedNumberSizes provides rememberMatchedSizes(selectedPage?.id, items, isGrid),
      ) {
        if (showResults) {
          DashboardSearchResults(
            // Not under the top bar, since sticky headers ignore content padding and would hide
            // behind it
            modifier = Modifier.padding(innerPadding),
            query = query,
            state = searchState,
            listState = searchListState,
            onAction = onAction,
          )
        } else {
          ReportsDashboardContent(
            modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
            contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
            items = items,
            pinnedIds = pinnedIds,
            observer = observer,
            isGrid = isGrid,
            listState = listState,
            gridState = gridState,
            reorder = reorder,
            onAction = onAction,
          )
        }
      }

      DashboardFabs(
        isExpanded = isScrollingUp(showResults, isGrid, searchListState, gridState, listState),
        isVisible = !reorder.isEditing,
        canCreate = !items.isNullOrEmpty(),
        isSearching = isSearching,
        query = query,
        onAction = onAction,
      )

      Column(modifier = Modifier.align(BottomCenter)) {
        EditFabs(
          // With nothing to save, the button just stops editing
          saveText = if (reorder.hasChanges) Strings.commonSave else Strings.commonDone,
          discardText = Strings.commonDiscard,
          onSave = ::save,
          onDiscard = reorder::revert,
          isSaveVisible = reorder.isEditing,
          isDiscardVisible = reorder.isEditing && reorder.hasChanges,
          isExpanded = isScrollingUp(false, isGrid, searchListState, gridState, listState),
        )
        BottomSpacing()
      }
    }
  }

  if (showSavePrompt) {
    SaveOrderDialog(
      onSave = {
        showSavePrompt = false
        save()
      },
      onDiscard = {
        showSavePrompt = false
        reorder.discard()
      },
      onCancel = { showSavePrompt = false },
    )
  }
}

@Composable
private fun HideKeyboardWhileSearching(
  isSearching: Boolean,
  isGrid: Boolean,
  gridState: ScrollState,
  listState: LazyListState,
  searchListState: LazyListState,
) {
  if (!isSearching) return
  if (isGrid) HideKeyboardOnScroll(gridState) else HideKeyboardOnScroll(listState)
  HideKeyboardOnScroll(searchListState)
}

@Composable
private fun Modifier.hazedTopBar(
  state: HazedTopBarState,
  showResults: Boolean,
  isGrid: Boolean,
  gridState: ScrollState,
  listState: LazyListState,
): Modifier =
  hazedTopBar(
    state = state,
    scrollOffset = { if (isGrid) gridState.value.toFloat() else listState.topBarHazeOffset() },
    // The search results don't scroll behind the bar, so keep it on screen
    scrollable = {
      when {
        showResults -> null
        isGrid -> gridState
        else -> listState
      }
    },
  )

@Composable
private fun DashboardTopBar(
  pages: ImmutableList<DashboardPage>,
  selectedPage: DashboardPage?,
  canReorder: Boolean,
  reorder: DashboardReorderState,
  onStopEditing: () -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
  scrollBehavior: CollapsingTopBarBehavior? = null,
  view: DashboardView? = null,
  onViewChange: (DashboardView) -> Unit = {},
) {
  AktualTopAppBar(
    modifier = modifier,
    scrollBehavior = scrollBehavior,
    navigationIcon = {
      if (reorder.isEditing) {
        BackOrDiscardButton(
          hasChanges = reorder.hasChanges,
          discardText = Strings.reportsDashboardReorderCancel,
          onBack = onStopEditing,
          onDiscard = onStopEditing,
        )
      } else {
        NavDrawerOrBackIconButton()
      }
    },
    title = {
      if (reorder.isEditing) {
        Text(text = Strings.reportsDashboardReorder)
      } else {
        DashboardSelector(pages, selectedPage, onAction)
      }
    },
    actions = {
      if (reorder.isEditing) return@AktualTopAppBar
      DashboardMenu(
        page = selectedPage,
        canDelete = pages.size > 1,
        canReorder = canReorder,
        onReorder = reorder::startEditing,
        onAction = onAction,
        view = view,
        onViewChange = onViewChange,
      )
    },
  )
}

@Composable
private fun BoxScope.DashboardFabs(
  isExpanded: Boolean,
  isVisible: Boolean,
  canCreate: Boolean,
  isSearching: Boolean,
  query: String,
  onAction: OnAction<Action>,
) {
  SearchCornerFabs(
    isSearching = isSearching,
    query = query,
    contentDescription = Strings.reportsDashboardSearch,
    placeholder = Strings.reportsSearchPlaceholder,
    onOpenSearch = { onAction(OpenSearch) },
    onCloseSearch = { onAction(CloseSearch) },
    onQueryChange = { onAction(SetQuery(it)) },
    isSearchVisible = isVisible,
    isFaded = !isExpanded,
    end = {
      AktualFab(
        text = Strings.commonCreate,
        icon = AktualIcons.Add,
        isVisible = isVisible && canCreate,
        isExpanded = isExpanded,
        onClick = { onAction(CreateNewReport) },
      )
    },
  )
}

@Composable
private fun isScrollingUp(
  showResults: Boolean,
  showGrid: Boolean,
  searchListState: LazyListState,
  gridState: ScrollState,
  listState: LazyListState,
): Boolean =
  when {
    showResults -> searchListState.isScrollingUp()
    showGrid -> gridState.isScrollingUp()
    else -> listState.isScrollingUp()
  }

@Composable
private fun SaveOrderDialog(onSave: () -> Unit, onDiscard: () -> Unit, onCancel: () -> Unit) =
  AktualAlertDialog(
    title = Strings.reportsDashboardReorderSaveTitle,
    onDismissRequest = onCancel,
    buttons = {
      DialogTextButton(
        kind = Destructive,
        text = Strings.commonDiscard,
        onClick = onDiscard,
      )
      DialogTextButton(kind = Primary, text = Strings.commonSave, onClick = onSave)
    },
    content = { Text(Strings.reportsDashboardReorderSaveMessage) },
  )

@Composable
private fun rememberReorderState(
  listState: LazyListState,
  items: ImmutableList<DashboardItem>?,
): DashboardReorderState {
  // Keyed on the page's list, so each page has its own
  val reorder =
    rememberSaveable(listState, saver = DashboardReorderState.Saver) { DashboardReorderState() }
  val ids = remember(items) { items.orEmpty().map { it.id } }
  SideEffect { reorder.sync(ids) }
  return reorder
}

// Not SaveableStateProvider: its ReusableContent recycles the top bar's dropdown popup between
// pages and leaks it
@Composable
private fun rememberPageListState(page: DashboardPageId?): LazyListState {
  val states = rememberSaveable(saver = PageListStatesSaver) { mutableMapOf() }
  return remember(page) { states.getOrPut(page?.value.orEmpty()) { LazyListState() } }
}

@Composable
private fun rememberPageScrollState(page: DashboardPageId?): ScrollState {
  val states = rememberSaveable(saver = PageScrollStatesSaver) { mutableMapOf() }
  return remember(page) { states.getOrPut(page?.value.orEmpty()) { ScrollState(initial = 0) } }
}

@Composable
private fun rememberListDrag(
  reorder: DashboardReorderState,
  listState: LazyListState,
): ListDragState {
  val scope = rememberCoroutineScope()
  val drag = remember(reorder, listState) { ListDragState(reorder, listState, scope) }
  DisposableEffect(reorder, drag) {
    reorder.drag = drag
    onDispose { if (reorder.drag === drag) reorder.drag = null }
  }
  return drag
}

private const val PINNED_SNACKBAR = "pinned"
private const val DRAGGED_SCALE = 1.03f
private val AutoScrollEdge = 64.dp
private val AutoScrollSpeed = 1000.dp

private val PageListStatesSaver: Saver<MutableMap<String, LazyListState>, Any> =
  mapSaver(
    save = { states ->
      states.mapValues { [_, state] ->
        intArrayOf(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
      }
    },
    restore = { saved ->
      saved.mapValuesTo(mutableMapOf()) { [_, value] ->
        val [index, offset] = value as? IntArray ?: return@mapValuesTo LazyListState()
        LazyListState(index, offset)
      }
    },
  )

private val PageScrollStatesSaver: Saver<MutableMap<String, ScrollState>, Any> =
  mapSaver(
    save = { states -> states.mapValues { [_, state] -> state.value } },
    restore = { saved ->
      saved.mapValuesTo(mutableMapOf()) { [_, value] -> ScrollState(value as? Int ?: 0) }
    },
  )

@Composable
private fun ReportsDashboardContent(
  items: ImmutableList<DashboardItem>?,
  pinnedIds: ImmutableSet<WidgetId>,
  observer: DashboardItemObserver,
  isGrid: Boolean,
  listState: LazyListState,
  gridState: ScrollState,
  reorder: DashboardReorderState,
  onAction: OnAction<Action>,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  when {
    items == null && isGrid -> ContentLoadingGrid(contentPadding, modifier)
    items == null -> ContentLoading(contentPadding, modifier)
    items.isEmpty() -> ContentEmpty(onAction, modifier)
    isGrid ->
      ContentGrid(
        items = items,
        pinnedIds = pinnedIds,
        observer = observer,
        scrollState = gridState,
        reorder = reorder,
        onAction = onAction,
        contentPadding = contentPadding,
        modifier = modifier,
      )
    else ->
      Box(modifier = modifier) {
        MatchedNumbersMeasurer(
          modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
          items = items,
          observer = observer,
        )
        ContentList(
          items = items,
          pinnedIds = pinnedIds,
          observer = observer,
          listState = listState,
          reorder = reorder,
          onAction = onAction,
          contentPadding = contentPadding,
        )
      }
  }
}

@Composable
private fun ContentLoading(contentPadding: PaddingValues, modifier: Modifier = Modifier) =
  Column(
    modifier = modifier.padding(horizontal = Dimens.ScreenPadding).padding(contentPadding),
    verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
  ) {
    repeat(times = 5) { ShimmerDashboardItem() }
  }

@Composable
private fun ContentLoadingGrid(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
  val grid = remember { loadingGrid(count = 6) }
  DashboardGridLayout(
    grid = grid,
    modifier = modifier.padding(horizontal = Dimens.ScreenPadding).padding(contentPadding),
  ) {
    grid.placements.fastForEach { placement ->
      ShimmerDashboardItem(modifier = Modifier.layoutId(placement.id), fillHeight = true)
    }
  }
}

@Composable
private fun ContentEmpty(onAction: OnAction<Action>, modifier: Modifier = Modifier) =
  FailureScreen(
    modifier = modifier,
    title = Strings.reportsDashboardEmpty,
    reason = null,
    icon = AktualIcons.Reports,
    tone = Neutral,
    action =
      FailureAction(
        text = { Strings.reportsDashboardCreate },
        icon = AktualIcons.Add,
        onClick = { onAction(CreateNewReport) },
      ),
  )

@Composable
private fun ContentList(
  items: ImmutableList<DashboardItem>,
  pinnedIds: ImmutableSet<WidgetId>,
  observer: DashboardItemObserver,
  listState: LazyListState,
  reorder: DashboardReorderState,
  onAction: OnAction<Action>,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  // Only one card can be swiped open at a time
  var openItemId by remember { mutableStateOf<WidgetId?>(null) }
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val isEditing = reorder.isEditing
  val canPin = LocalCanPinReports.current
  val customReportNames = LocalCustomReportNames.current
  val ordered =
    remember(items, reorder.order) {
      val byId = items.associateBy { it.id }
      reorder.order.mapNotNull(byId::get).ifEmpty { items }
    }

  SideEffect(isEditing) { openItemId = null }

  val drag = rememberListDrag(reorder, listState)

  LaunchedEffect(drag, drag.held) {
    val held = drag.held ?: return@LaunchedEffect
    with(density) { drag.autoScroll(held, AutoScrollEdge.toPx(), AutoScrollSpeed.toPx()) }
  }

  LazyColumn(
    modifier =
      modifier.scrollbar(listState, contentPadding).padding(horizontal = Dimens.ScreenPadding),
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
  ) {
    itemsIndexed(
      items = ordered,
      key = { _, item -> item.id.value },
      contentType = { _, item -> item.meta::class },
    ) { index, item ->
      // Derived per card, so only the cards that change recompose
      val isDragged by remember(item.id) { derivedStateOf { drag.dragged == item.id } }
      val isOpen by remember(item.id) { derivedStateOf { openItemId == item.id } }
      DashboardItem(
        // The handle comes first, so its gesture survives the rest of the chain changing
        modifier =
          Modifier.reorderHandle(drag, item.id, haptics)
            .then(
              if (isDragged) {
                Modifier.zIndex(1f).graphicsLayer {
                  translationY = drag.offsetOf(item.id)
                  scaleX = DRAGGED_SCALE
                  scaleY = DRAGGED_SCALE
                }
              } else {
                Modifier.animateItem().wiggle(enabled = isEditing, index = index)
              },
            ),
        item = item,
        isPinned = item.id in pinnedIds,
        observer = observer,
        isOpen = isOpen,
        onOpenChange = { open ->
          openItemId =
            when {
              open -> item.id
              openItemId == item.id -> null
              else -> openItemId
            }
        },
        onAction = onAction,
        isEditing = isEditing,
        canPin = canPin,
        customReportNames = customReportNames,
      )
    }

    item {
      // Room to scroll the last report out from under the FABs
      VerticalSpacer(FabClearance)
      BottomSpacing()
    }
  }
}

@Composable
private fun ContentGrid(
  items: ImmutableList<DashboardItem>,
  pinnedIds: ImmutableSet<WidgetId>,
  observer: DashboardItemObserver,
  scrollState: ScrollState,
  reorder: DashboardReorderState,
  onAction: OnAction<Action>,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val canPin = LocalCanPinReports.current
  val customReportNames = LocalCustomReportNames.current
  val isEditing = reorder.isEditing
  val drag = rememberGridDrag(reorder, scrollState)
  val topInset = with(density) { contentPadding.calculateTopPadding().toPx() }
  val order = reorder.order
  val grid =
    remember(items, order) {
      // Stored layouts that don't fit the grid are shown as upstream shows them, until reordered
      if (order.isEmpty() || order == items.map { it.id }) {
        dashboardGrid(items)
      } else {
        dashboardGrid(items, order)
      }
    }

  LaunchedEffect(drag, drag.held) {
    val held = drag.held ?: return@LaunchedEffect
    with(density) { drag.autoScroll(held, AutoScrollEdge.toPx(), AutoScrollSpeed.toPx()) }
  }

  // Fills the screen even with few reports, since the scroll clips a dragged card to its bounds
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { drag.placeViewport(it, topInset) }
        .verticalScrollWithBar(scrollState, contentPadding)
        .padding(contentPadding)
        .padding(horizontal = Dimens.ScreenPadding),
  ) {
    LookaheadScope {
      DashboardGridLayout(
        grid = grid,
        dragged = drag.dragged,
        dragPosition = { drag.position.round() },
        onPlaced = { slots, coordinates -> drag.place(order, slots, coordinates) },
      ) {
        items.fastForEachIndexed { index, item ->
          key(item.id.value) {
            val isDragged = drag.dragged == item.id
            val isMovable = isEditing && !isDragged
            DashboardItem(
              modifier =
                Modifier.layoutId(item.id)
                  .then(
                    if (isEditing) Modifier.gridReorderHandle(drag, item.id, haptics) else Modifier,
                  )
                  .then(if (isMovable) Modifier.animateBounds(this@LookaheadScope) else Modifier)
                  .wiggle(enabled = isMovable, index = index)
                  .graphicsLayer {
                    val scale = if (isDragged) DRAGGED_SCALE else 1f
                    scaleX = scale
                    scaleY = scale
                  },
              item = item,
              isPinned = item.id in pinnedIds,
              observer = observer,
              isOpen = false,
              onOpenChange = {},
              onAction = onAction,
              isEditing = isEditing,
              isGrid = true,
              canPin = canPin,
              customReportNames = customReportNames,
            )
          }
        }
      }
    }

    // Room to scroll the last report out from under the FABs
    VerticalSpacer(FabClearance)
    BottomSpacing()
  }
}

@Composable
private fun rememberGridDrag(
  reorder: DashboardReorderState,
  scrollState: ScrollState,
): GridDragState {
  val scope = rememberCoroutineScope()
  val drag = remember(reorder, scrollState) { GridDragState(reorder, scrollState, scope) }
  DisposableEffect(reorder, drag) {
    reorder.drag = drag
    onDispose { if (reorder.drag === drag) reorder.drag = null }
  }
  return drag
}

@Preview
@TabletPreview
@Composable
private fun PreviewReportsDashboardScaffold(
  @PreviewParameter(ReportsDashboardScaffoldProvider::class)
  params: ColorParams<ReportsDashboardScaffoldParams>,
) =
  PreviewWithColorParams(params) {
    ReportsDashboardScaffold(
      pages = pages,
      selectedPage = pages.firstOrNull(),
      items = items,
      pinnedIds = persistentSetOf(),
      canPin = true,
      observer = { if (chartData == null) flowOf() else flowOf(chartData) },
      onAction = {},
    )
  }

private data class ReportsDashboardScaffoldParams(
  val pages: ImmutableList<DashboardPage>,
  val items: ImmutableList<DashboardItem>?,
  val chartData: ChartData?,
)

private class ReportsDashboardScaffoldProvider :
  ColorParamsProvider<ReportsDashboardScaffoldParams>(
    "Loaded" to
      ReportsDashboardScaffoldParams(
        pages =
          persistentListOf(
            DashboardPage(DashboardPageId("a"), "Main"),
            DashboardPage(DashboardPageId("b"), "Savings"),
          ),
        items = PREVIEW_DASHBOARD_ITEMS,
        chartData = PREVIEW_CASH_FLOW_DATA,
      ),
    "Empty" to
      ReportsDashboardScaffoldParams(
        pages = persistentListOf(),
        items = persistentListOf(),
        chartData = null,
      ),
    "Loading" to
      ReportsDashboardScaffoldParams(pages = persistentListOf(), items = null, chartData = null),
  )

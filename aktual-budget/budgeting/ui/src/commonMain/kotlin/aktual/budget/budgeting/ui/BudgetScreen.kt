package aktual.budget.budgeting.ui

import aktual.budget.budgeting.domain.UndoToken
import aktual.budget.budgeting.vm.BudgetEvent
import aktual.budget.budgeting.vm.BudgetEvent.TemplatesApplied
import aktual.budget.budgeting.vm.BudgetEvent.TemplatesPassed
import aktual.budget.budgeting.vm.BudgetEvent.Updated
import aktual.budget.budgeting.vm.BudgetState
import aktual.budget.budgeting.vm.BudgetViewModel
import aktual.budget.budgeting.vm.CategoryEditViewModel
import aktual.budget.budgeting.vm.CategoryTarget
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Calendar3
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.PiggyBank
import aktual.core.icons.Refresh
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.icons.material.DragIndicator
import aktual.core.icons.material.MaterialIcons
import aktual.core.l10n.Res
import aktual.core.l10n.Strings
import aktual.core.l10n.budgeting_templates_applied
import aktual.core.l10n.budgeting_templates_passed
import aktual.core.l10n.budgeting_templates_up_to_date
import aktual.core.l10n.budgeting_updated
import aktual.core.l10n.common_undo
import aktual.core.nav.BudgetCategoryNavigator
import aktual.core.nav.ReorderCategoriesNavigator
import aktual.core.nav.TransactionsNavigator
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.CornerFabs
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import aktual.core.ui.StuckHeaders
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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.datetime.YearMonth
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

@Composable
internal fun BudgetScreen(
  month: YearMonth?,
  transactions: TransactionsNavigator,
  categories: BudgetCategoryNavigator,
  reorder: ReorderCategoriesNavigator,
  modifier: Modifier = Modifier,
  viewModel: BudgetViewModel = budgetViewModel(month),
  editor: CategoryEditViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbars = LocalSnackbars.current

  // A newer change replaces the snackbar, as only the latest can be undone
  LaunchedEffect(viewModel) {
    viewModel.events.collect { event -> snackbars.show(key = viewModel) { show(event, viewModel) } }
  }

  LaunchedEffect(editor) {
    editor.events.collect { event ->
      snackbars.show(key = editor) { showUpdated(onUndo = { editor.undo(event.token) }) }
    }
  }

  BudgetScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        Retry -> viewModel.retry()
        is ShowMonth -> viewModel.showMonth(action.month)
        PreviousMonth -> viewModel.previousMonth()
        NextMonth -> viewModel.nextMonth()
        ShowToday -> viewModel.showToday()
        is SetMonthCount -> viewModel.setMonthCount(action.count)
        is SetFittingMonths -> viewModel.setFittingMonths(action.count)
        ToggleSpent -> viewModel.toggleSpent()
        ToggleHidden -> viewModel.toggleHidden()
        is ToggleGroup -> viewModel.toggleCollapsed(action.id)
        ReviewUncategorised -> transactions.uncategorised()
        ReorderCategories -> reorder()
        is OpenCategory -> categories(action.category, action.month)
        // The scaffold opens the sheet
        is OpenSheet -> Unit
        is BudgetWrite -> viewModel.write(action)
        is CategoryEdit -> editor.edit(action)
      }
    },
  )

  val dialog by editor.dialog.collectAsStateWithLifecycle()
  dialog?.let { CategoryEditDialog(dialog = it, onAction = editor::onAction) }

  val report by viewModel.report.collectAsStateWithLifecycle()
  report?.let { TemplateReportSheet(report = it, onDismiss = viewModel::dismissReport) }
}

private fun CategoryEditViewModel.edit(action: CategoryEdit) {
  when (action) {
    AddCategory -> startAdd()
    is RenameGroup -> startRename(CategoryTarget.Group(action.id, action.name))
    is SetGroupHidden -> setGroupHidden(action.id, action.hidden)
    is DeleteGroup -> startDelete(CategoryTarget.Group(action.id, action.name))
  }
}

@Composable
private fun TopBarActions(
  state: BudgetState,
  isCompact: Boolean,
  onAction: OnAction<BudgetAction>,
) {
  if (state is Loaded) {
    if (!isCompact && state.maxMonthCount > 1) {
      MonthCountSelector(count = state.monthCount, max = state.maxMonthCount, onAction = onAction)
    }
    BudgetMenu(state = state, withMonthActions = isCompact, onAction = onAction)
  } else if (state == Loading) {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.commonMoreOptions,
      isEnabled = false,
      onClick = {},
    )
  }
}

@Composable
private fun AddFab(isVisible: Boolean, listState: LazyListState?, onClick: () -> Unit) =
  AktualFab(
    text = Strings.commonAdd,
    icon = AktualIcons.Add,
    isVisible = isVisible,
    isExpanded = listState?.isScrollingUp() != false,
    onClick = onClick,
  )

private fun BudgetViewModel.write(action: BudgetWrite) {
  when (action) {
    is SetBudget -> setBudget(action.month, action.category, action.input)
    is ApplyQuickAction -> apply(action)
    is ApplyGroupQuickAction -> apply(action)
    is ApplyMonthAction -> apply(action)
    is TransferBudget -> transfer(action.month, action.input, action.from, action.to)
    is CoverOverspending -> coverOverspending(action.month, action.to, action.from, action.input)
    is ToggleCarryover -> setCarryover(action.month, action.category, action.enabled)
    is HoldBudget -> hold(action.month, action.input)
    is ResetHold -> resetHold(action.month)
    is TransferAvailable -> transferAvailable(action.month, action.input, action.category)
    is CoverOverbudgeted -> coverOverbudgeted(action.month, action.category, action.input)
  }
}

private fun BudgetViewModel.apply(action: ApplyMonthAction) {
  val month = action.month
  when (action.action) {
    CopyLastMonth -> copyPreviousMonth(month)
    SetZero -> setZero(month)
    Average3 -> setMonthAverage(month, months = 3)
    Average6 -> setMonthAverage(month, months = 6)
    Average12 -> setMonthAverage(month, months = 12)
    CheckTemplates -> checkTemplates(month)
    ApplyTemplates -> applyTemplates(month, overwrite = false)
    OverwriteTemplates -> applyTemplates(month, overwrite = true)
  }
}

private fun BudgetViewModel.apply(action: ApplyQuickAction) {
  val [month, category] = action
  when (action.action) {
    CopyLastMonth -> copyLastMonth(month, category)
    Average3 -> setAverage(month, category, months = 3)
    Average6 -> setAverage(month, category, months = 6)
    Average12 -> setAverage(month, category, months = 12)
    CopyToYearEnd -> copyToYearEnd(month, category)
    Template -> applyTemplate(month, category)
  }
}

private fun BudgetViewModel.apply(action: ApplyGroupQuickAction) {
  val [month, group] = action
  when (action.action) {
    CopyLastMonth -> copyGroupLastMonth(month, group)
    Average3 -> setGroupAverage(month, group, months = 3)
    Average6 -> setGroupAverage(month, group, months = 6)
    Average12 -> setGroupAverage(month, group, months = 12)
    CopyToYearEnd -> copyGroupToYearEnd(month, group)
    Template -> applyGroupTemplates(month, group)
  }
}

@Composable
private fun budgetViewModel(month: YearMonth?) =
  assistedMetroViewModel<BudgetViewModel, BudgetViewModel.Factory>(key = month.toString()) {
    create(month)
  }

@Composable
internal fun BudgetScaffold(
  state: BudgetState,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
  isCompact: Boolean = isCompactWidth(),
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  val pageListStates = remember { PageListStates() }
  val visibleMonth by rememberUpdatedState((state as? Loaded)?.month)
  val pagerState = if (isCompact && state is Loaded) rememberBudgetPagerState(state) else null
  var showMonthPicker by remember { mutableStateOf(false) }
  // Sheets opened from a sheet stack on top of it, and go back to it when closed
  var sheets by remember { mutableStateOf(persistentListOf<SheetRequest>()) }
  val latestOnAction by rememberUpdatedState(onAction)
  val handler = remember {
    OnAction<BudgetAction> { action ->
      if (action is OpenSheet) sheets = persistentListOf(action.sheet) else latestOnAction(action)
    }
  }
  val focusRequester = remember { FocusRequester() }

  fun visibleListState(): LazyListState {
    val pageListState = if (isCompact) pageListStates[visibleMonth] else null
    return pageListState ?: listState
  }

  LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

  Scaffold(
    modifier =
      modifier
        .fillMaxSize()
        .imePadding()
        .onKeyEvent { event -> event.changeMonth(state, handler) }
        .focusRequester(focusRequester)
        .focusable(),
    topBar = {
      AktualTopAppBar(
        modifier =
          Modifier.hazedTopBar(
            state = hazeState,
            scrollOffset = { visibleListState().topBarHazeOffset() },
            scrollable = { visibleListState() },
          ),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavDrawerOrBackIconButton() },
        title = {
          if (state is Loaded) {
            MonthSelector(
              modifier = Modifier.fillMaxWidth(),
              state = state,
              pagerState = pagerState,
              onAction = handler,
              onPickMonth = { showMonthPicker = true },
            )
          } else if (state == Loading) {
            ShimmerMonthSelector(modifier = Modifier.fillMaxWidth())
          } else {
            Text(text = Strings.commonBudget, maxLines = 1, overflow = Ellipsis)
          }
        },
        actions = { TopBarActions(state, isCompact, handler) },
      )
    },
  ) { innerPadding ->
    BoxWithConstraints {
      val fitting = if (isCompact) 1 else fittingMonths(maxWidth)
      SideEffect(fitting) { handler(SetFittingMonths(fitting)) }

      PageBackground()

      Box(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        BudgetContent(
          state = state,
          isCompact = isCompact,
          contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
          listState = listState,
          pagerState = pagerState,
          pageListStates = pageListStates,
          onAction = handler,
        )
      }

      CornerFabs(
        end = {
          AddFab(
            isVisible = state is Loaded,
            listState = if (isCompact) pageListStates[visibleMonth] else listState,
            onClick = { handler(AddCategory) },
          )
        },
      )
    }
  }

  if (showMonthPicker && state is Loaded) {
    MonthPickerSheet(state = state, onAction = handler, onDismiss = { showMonthPicker = false })
  }

  if (state is Loaded) {
    BudgetSheetStack(
      sheets = sheets,
      state = state,
      onAction = handler,
      onOpen = { sheet -> sheets = sheets.adding(sheet) },
      onChange = { sheets = it },
    )
  }
}

// The top sheet shows as a page of one sheet, which goes back to the one below when closed
@Composable
internal fun BudgetSheetStack(
  sheets: PersistentList<SheetRequest>,
  state: BudgetState.Loaded,
  onAction: OnAction<BudgetAction>,
  onOpen: (SheetRequest) -> Unit,
  onChange: (PersistentList<SheetRequest>) -> Unit,
) {
  val request = sheets.lastOrNull() ?: return
  if (request is ConfirmMonthSheet) {
    // A dialog, so it stays out of the sheet
    BudgetSheets(
      request = request,
      state = state,
      onAction = onAction,
      onDismiss = { onChange(persistentListOf()) },
    )
    return
  }

  val latestOnOpen by rememberUpdatedState(onOpen)
  val sheetHandler =
    remember(onAction) {
      OnAction<BudgetAction> { action ->
        if (action is OpenSheet) latestOnOpen(action.sheet) else onAction(action)
      }
    }
  SheetHost(onDismiss = { onChange(persistentListOf()) }) { host ->
    BudgetSheets(
      request = request,
      state = state,
      onAction = sheetHandler,
      onDismiss =
        if (sheets.size > 1) {
          { onChange(sheets.removingAt(sheets.lastIndex)) }
        } else {
          host.dismiss
        },
    )
  }
}

// Ctrl and the left or right arrow, as upstream's desktop budget
private fun KeyEvent.changeMonth(state: BudgetState, onAction: OnAction<BudgetAction>): Boolean {
  val canHandle = state is Loaded && type == KeyDown && isCtrlPressed
  return canHandle &&
    when (key) {
      DirectionLeft if state.canGoBack -> {
        onAction(PreviousMonth)
        true
      }

      DirectionRight if state.canGoForward -> {
        onAction(NextMonth)
        true
      }

      else -> false
    }
}

@Composable
private fun BudgetContent(
  state: BudgetState,
  isCompact: Boolean,
  contentPadding: PaddingValues,
  listState: LazyListState,
  pagerState: PagerState?,
  pageListStates: PageListStates,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  val listModifier = modifier.fillMaxSize()
  val topPadding = contentPadding.calculateTopPadding()

  when (state) {
    Loading -> LoadingTable(modifier = listModifier.padding(top = topPadding))

    Failed ->
      FailureScreen(
        modifier = modifier,
        title = Strings.budgetingFailureTitle,
        reason = Strings.commonUnexpectedError,
        action =
          FailureAction(
            text = { Strings.commonRetry },
            icon = AktualIcons.Refresh,
            onClick = { onAction(Retry) },
          ),
      )

    is Loaded ->
      when {
        state.isEmpty ->
          FailureScreen(
            modifier = modifier,
            title = Strings.budgetingEmpty,
            reason = null,
            icon = AktualIcons.PiggyBank,
            tone = Neutral,
            action = null,
          )

        isCompact && pagerState != null ->
          BudgetPager(
            modifier = listModifier,
            state = state,
            pagerState = pagerState,
            topPadding = topPadding,
            pageListStates = pageListStates,
            onAction = onAction,
          )

        else ->
          BudgetColumns(
            modifier = listModifier,
            state = state,
            listState = listState,
            onAction = onAction,
            topPadding = topPadding,
          )
      }
  }
}

@Composable
private fun LoadingTable(modifier: Modifier = Modifier) =
  Column(modifier = modifier.padding(BudgetDS.listPadding)) {
    ShimmerBudgetTable()
    BottomSpacing()
  }

// Each page of the pager scrolls on its own
@Stable
private class PageListStates {
  private val states = mutableStateMapOf<YearMonth, LazyListState>()

  operator fun get(month: YearMonth?): LazyListState? = states[month]

  operator fun set(month: YearMonth, state: LazyListState?) {
    if (state == null) states -= month else states[month] = state
  }
}

// One month per page, between the budget's bounds
@Composable
private fun rememberBudgetPagerState(state: BudgetState.Loaded): PagerState =
  rememberPagerState(initialPage = state.earliest.monthsUntil(state.month)) {
    state.earliest.monthsUntil(state.latest) + 1
  }

@Composable
private fun BudgetPager(
  state: BudgetState.Loaded,
  pagerState: PagerState,
  topPadding: Dp,
  pageListStates: PageListStates,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  val page = state.earliest.monthsUntil(state.month)
  val shownPage by rememberUpdatedState(page)
  val earliest by rememberUpdatedState(state.earliest)

  // The arrows, the month picker and Today move the pager. Always animate, since a cancelled
  // animation can leave the pager part way between pages
  LaunchedEffect(page) { pagerState.animateScrollToPage(page) }

  // And swiping moves the month. Ignore an animation cut off between pages by a quick tap
  LaunchedEffect(pagerState) {
    snapshotFlow {
      val atRest = !pagerState.isScrollInProgress && pagerState.currentPageOffsetFraction == 0f
      if (atRest) pagerState.currentPage else null
    }
      .filterNotNull()
      .collect { settled ->
        if (settled != shownPage) onAction(ShowMonth(earliest.plus(settled, MONTH)))
      }
  }

  HorizontalPager(modifier = modifier, state = pagerState, key = { it }) { index ->
    val month = state.earliest.plus(index, MONTH)
    val budget = state[month]
    val listState = rememberLazyListState()
    val stuck = remember(listState, topPadding) { StuckHeaders(listState, topPadding) }

    DisposableEffect(month, listState) {
      pageListStates[month] = listState
      onDispose { pageListStates[month] = null }
    }

    if (budget == null) {
      LoadingTable(modifier = Modifier.fillMaxSize().padding(top = topPadding))
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().scrollbar(listState, PaddingValues(top = topPadding)),
        state = listState,
        contentPadding = BudgetDS.listPadding(top = topPadding),
      ) {
        budgetTable(budget, state.type, state.showSpent, stuck, onAction)
        item(key = "bottom") {
          // Room to scroll the last row out from under the add button
          VerticalSpacer(FabClearance)
          BottomSpacing()
        }
      }
    }
  }
}

@Composable
private fun BudgetMenu(
  state: BudgetState.Loaded,
  withMonthActions: Boolean,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.commonMoreOptions,
      onClick = { expanded = true },
    )

    AktualDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      if (state.month != state.current) {
        AktualDropdownMenuItem(
          text = Strings.commonToday,
          leadingIcon = AktualIcons.Calendar3,
          onClick = {
            expanded = false
            onAction(ShowToday)
          },
        )
      }

      val showHidden = state.showHidden
      val hiddenText =
        if (showHidden) Strings.commonHideHiddenCategories else Strings.commonShowHiddenCategories
      AktualDropdownMenuItem(
        text = hiddenText,
        leadingIcon = if (showHidden) AktualIcons.ViewHide else AktualIcons.ViewShow,
        onClick = {
          expanded = false
          onAction(ToggleHidden)
        },
      )

      AktualDropdownMenuItem(
        text = Strings.budgetingReorder,
        leadingIcon = MaterialIcons.DragIndicator,
        onClick = {
          expanded = false
          onAction(ReorderCategories)
        },
      )

      // Expanded widths have a menu on each month's summary instead
      if (withMonthActions) {
        monthActions(state.month, state.templatesEnabled, onAction).fastForEach { item ->
          AktualDropdownMenuItem(
            text = item.label,
            onClick = {
              expanded = false
              item.onClick()
            },
          )
        }
      }
    }
  }
}

internal suspend fun SnackbarHostState.showUpdated(onUndo: () -> Unit) {
  val result =
    showNoticeSnackbar(
      message = getString(Res.string.budgeting_updated),
      actionLabel = getString(Res.string.common_undo),
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed) onUndo()
}

private suspend fun SnackbarHostState.show(event: BudgetEvent, viewModel: BudgetViewModel) {
  when (event) {
    is Updated -> showUpdated(onUndo = { viewModel.undo(event.token) })
    is TemplatesApplied -> showTemplatesApplied(event, onUndo = viewModel::undo)
    TemplatesPassed -> showNoticeSnackbar(getString(Res.string.budgeting_templates_passed))
  }
}

// Undo is only offered when something changed
private suspend fun SnackbarHostState.showTemplatesApplied(
  event: TemplatesApplied,
  onUndo: (UndoToken) -> Unit,
) {
  val message =
    if (event.count == 0) {
      getString(Res.string.budgeting_templates_up_to_date)
    } else {
      getPluralString(Res.plurals.budgeting_templates_applied, event.count, event.count)
    }
  val token = event.token
  val result =
    showNoticeSnackbar(
      message = message,
      actionLabel = token?.let { getString(Res.string.common_undo) },
      duration = SnackbarDuration.Long,
    )
  if (result == ActionPerformed && token != null) onUndo(token)
}

private class BudgetStateProvider :
  ColorParamsProvider<BudgetState>(
    "Envelope" to PREVIEW_ENVELOPE,
    "Envelope goals" to PREVIEW_ENVELOPE.withPreviewGoals(),
    "Tracking" to PREVIEW_TRACKING,
    "Tracking goals" to PREVIEW_TRACKING.withPreviewGoals(),
    "Empty" to PREVIEW_EMPTY,
    "Loading" to Loading,
    "Failed" to Failed,
  )

@PortraitPreview
@Composable
private fun PreviewBudgetScaffold(
  @PreviewParameter(BudgetStateProvider::class) params: ColorParams<BudgetState>,
) =
  PreviewWithColorParams(params) {
    BudgetScaffold(state = this, onAction = {}, isCompact = true)
  }

private class BudgetColumnsProvider :
  ColorParamsProvider<BudgetState>(
    "One column" to previewColumns(count = 1),
    "Two columns" to previewColumns(count = 2),
    "Two columns goals" to previewColumns(count = 2).withPreviewGoals(),
    "Four columns" to previewColumns(count = 4),
    "Three columns tracking" to previewColumns(count = 3, type = Tracking),
  )

@Preview(widthDp = 1440, heightDp = 900, locale = "en")
@Composable
private fun PreviewBudgetColumns(
  @PreviewParameter(BudgetColumnsProvider::class) params: ColorParams<BudgetState>,
) =
  PreviewWithColorParams(params) {
    BudgetScaffold(state = this, onAction = {}, isCompact = false)
  }

internal object BudgetDS {
  val listPadding = listPadding(top = 0.dp)
  val valueWidth = 104.dp
  val balanceWidth = 96.dp
  val rowHeight = 44.dp
  val headerHeight = 36.dp
  val rowPadding = Dimens.VeryLarge
  val categoryIndent = 32.dp

  fun listPadding(top: Dp) =
    PaddingValues(
      start = Dimens.ScreenPadding,
      end = Dimens.ScreenPadding,
      top = Dimens.ScreenPadding + top,
    )
}

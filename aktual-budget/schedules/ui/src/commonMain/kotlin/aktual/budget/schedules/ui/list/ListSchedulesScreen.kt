package aktual.budget.schedules.ui.list

import aktual.budget.model.ScheduleId
import aktual.budget.model.ScheduleSort
import aktual.budget.schedules.domain.Schedule
import aktual.budget.schedules.ui.list.ListSchedulesPreview.scheduleA
import aktual.budget.schedules.ui.list.ListSchedulesPreview.scheduleB
import aktual.budget.schedules.ui.post.PostScheduleSheet
import aktual.budget.schedules.ui.post.showPostFailed
import aktual.budget.schedules.ui.post.showPosted
import aktual.budget.schedules.ui.post.showUnpostFailed
import aktual.budget.schedules.vm.list.Empty
import aktual.budget.schedules.vm.list.Failure
import aktual.budget.schedules.vm.list.ListSchedulesEvent
import aktual.budget.schedules.vm.list.ListSchedulesEvent.CompleteFailed
import aktual.budget.schedules.vm.list.ListSchedulesEvent.Completed
import aktual.budget.schedules.vm.list.ListSchedulesEvent.DeleteFailed
import aktual.budget.schedules.vm.list.ListSchedulesEvent.Deleted
import aktual.budget.schedules.vm.list.ListSchedulesEvent.PostFailed
import aktual.budget.schedules.vm.list.ListSchedulesEvent.Posted
import aktual.budget.schedules.vm.list.ListSchedulesEvent.RestartFailed
import aktual.budget.schedules.vm.list.ListSchedulesEvent.RestoreFailed
import aktual.budget.schedules.vm.list.ListSchedulesEvent.UnpostFailed
import aktual.budget.schedules.vm.list.ListSchedulesState
import aktual.budget.schedules.vm.list.ListSchedulesViewModel
import aktual.budget.schedules.vm.list.Loading
import aktual.budget.schedules.vm.list.Success
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Calendar3
import aktual.core.icons.Cog
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Refresh
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.icons.material.Sort
import aktual.core.l10n.Strings
import aktual.core.nav.EditScheduleNavigator
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.HideKeyboardOnScroll
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ScrollToTopOnNewQuery
import aktual.core.ui.SearchCornerFabs
import aktual.core.ui.SearchMessage
import aktual.core.ui.Snackbars
import aktual.core.ui.SortDialog
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun ListSchedulesScreen(
  editSchedule: EditScheduleNavigator,
  modifier: Modifier = Modifier,
  viewModel: ListSchedulesViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val showCompleted by viewModel.showCompleted.collectAsStateWithLifecycle()
  val today by viewModel.today.collectAsStateWithLifecycle()
  val query by viewModel.query.collectAsStateWithLifecycle()
  var isSearching by rememberSaveable { mutableStateOf(false) }
  val snackbars = LocalSnackbars.current
  var posting by remember { mutableStateOf<Schedule?>(null) }

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event -> snackbars.showEvent(event, viewModel) }
  }

  posting?.let { schedule ->
    PostScheduleSheet(
      nextDate = schedule.nextDate,
      today = today,
      onPost = { date -> viewModel.post(schedule, date) },
      onDismiss = { posting = null },
    )
  }

  ListSchedulesScaffold(
    modifier = modifier,
    state = state,
    showCompleted = showCompleted,
    isSearching = isSearching,
    query = query,
    onAction = { action ->
      when (action) {
        Retry -> viewModel.retry()
        CreateNew -> editSchedule()
        is Open -> editSchedule(action.id)
        OpenSearch -> isSearching = true
        CloseSearch -> {
          isSearching = false
          viewModel.setQuery("")
        }
        is SetQuery -> viewModel.setQuery(action.query)
        is Delete -> viewModel.delete(action.schedule)
        is Post -> posting = action.schedule
        is Complete -> viewModel.complete(action.schedule)
        is Restart -> viewModel.restart(action.schedule)
        is SetSort -> viewModel.setSort(action.sort)
        is SetShowCompleted -> viewModel.setShowCompleted(action.show)
      }
    },
  )
}

private fun Snackbars.showEvent(event: ListSchedulesEvent, viewModel: ListSchedulesViewModel) =
  when (event) {
    is Deleted -> show { showDeleted(event, onUndo = viewModel::undoDelete) }
    is DeleteFailed -> show { showDeleteFailed(event) }
    is RestoreFailed -> show { showRestoreFailed(event) }
    is Completed -> show { showCompleted(event, onUndo = viewModel::undoComplete) }
    is CompleteFailed -> show { showCompleteFailed(event) }
    is RestartFailed -> show { showRestartFailed(event) }
    is Posted ->
      show { showPosted(event.schedule.name, event.posted) { viewModel.undoPost(event) } }
    is PostFailed -> show { showPostFailed(event.schedule.name) }
    is UnpostFailed -> show { showUnpostFailed(event.schedule.name) }
  }

@Composable
internal fun ListSchedulesScaffold(
  state: ListSchedulesState,
  showCompleted: Boolean,
  onAction: OnAction<ListSchedulesAction>,
  modifier: Modifier = Modifier,
  isSearching: Boolean = false,
  query: String = "",
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  val successState = state as? Success

  if (isSearching) HideKeyboardOnScroll(listState)
  ScrollToTopOnNewQuery(listState, successState?.query)
  var showSortDialog by remember { mutableStateOf(false) }
  var showSettingsSheet by remember { mutableStateOf(false) }

  if (showSettingsSheet) {
    ListSchedulesSettingsSheet(
      showCompleted = showCompleted,
      onAction = onAction,
      onDismiss = { showSettingsSheet = false },
    )
  }

  if (showSortDialog) {
    val sort = successState?.sort ?: Default
    SortDialog(
      fields = ScheduleSort.Field.Entries,
      field = sort.field,
      direction = sort.direction,
      fieldLabel = { it.label() },
      onConfirm = { field, direction ->
        onAction(SetSort(ScheduleSort(field, direction)))
        showSortDialog = false
      },
      onDismiss = { showSortDialog = false },
    )
  }

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavDrawerOrBackIconButton() },
        title = { Text(text = Strings.commonSchedules) },
        actions = {
          ListSchedulesMenu(
            showSort = successState != null,
            onSort = { showSortDialog = true },
            onSettings = { showSettingsSheet = true },
          )
        },
      )
    },
  ) { innerPadding ->
    Box {
      PageBackground()

      Box(
        modifier =
          Modifier.padding(horizontal = Dimens.ScreenPadding)
            .hazedTopBarContent(hazeState, innerPadding),
        contentAlignment = Center,
      ) {
        ListSchedulesContent(
          state = state,
          contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
          onAction = onAction,
          listState = listState,
        )
      }

      val isExpanded = listState.isScrollingUp()
      SearchCornerFabs(
        isSearching = isSearching,
        query = query,
        contentDescription = Strings.commonSearch,
        placeholder = Strings.listSchedulesSearchPlaceholder,
        onOpenSearch = { onAction(OpenSearch) },
        onCloseSearch = { onAction(CloseSearch) },
        onQueryChange = { onAction(SetQuery(it)) },
        isSearchVisible = successState != null,
        isFaded = !isExpanded,
        end = {
          AktualFab(
            text = Strings.commonCreate,
            icon = AktualIcons.Add,
            isVisible = state != Empty,
            isExpanded = isExpanded,
            onClick = { onAction(CreateNew) },
          )
        },
      )
    }
  }
}

@Composable
private fun ListSchedulesContent(
  state: ListSchedulesState,
  contentPadding: PaddingValues,
  onAction: OnAction<ListSchedulesAction>,
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.Top,
    horizontalAlignment = CenterHorizontally,
  ) {
    when (state) {
      Loading -> {
        Column(
          modifier = Modifier.limitContentWidth(ListMaxWidth).padding(contentPadding),
          verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
        ) {
          repeat(times = 10) { ShimmerListSchedulesItem() }
          BottomSpacing()
        }
      }
      Empty -> {
        FailureScreen(
          title = Strings.listSchedulesEmpty,
          reason = null,
          icon = AktualIcons.Calendar3,
          tone = Neutral,
          action =
            FailureAction(
              text = { Strings.commonCreateNew },
              icon = AktualIcons.Add,
              onClick = { onAction(CreateNew) },
            ),
        )
      }
      is Failure -> {
        FailureScreen(
          title = Strings.listSchedulesFailurePrefix,
          reason = state.cause ?: Strings.commonUnknownCause,
          action =
            FailureAction(
              text = { Strings.commonRetry },
              icon = AktualIcons.Refresh,
              onClick = { onAction(Retry) },
            ),
        )
      }
      is Success -> {
        if (state.schedules.isEmpty()) {
          SearchMessage(
            icon = MaterialIcons.SearchOff,
            text = Strings.listSchedulesSearchNoResults(state.query),
          )
        } else {
          ContentSuccess(
            schedules = state.schedules,
            query = state.query,
            listState = listState,
            contentPadding = contentPadding,
            onAction = onAction,
          )
        }
      }
    }
  }
}

@Composable
private fun ContentSuccess(
  schedules: ImmutableList<Schedule>,
  query: String,
  listState: LazyListState,
  contentPadding: PaddingValues,
  onAction: OnAction<ListSchedulesAction>,
  modifier: Modifier = Modifier,
) {
  // only one row may be swiped open at a time - opening another closes the previous one
  var openId by remember { mutableStateOf<ScheduleId?>(null) }

  LimitedWidthBox(modifier = modifier, contentPadding = contentPadding) { padding ->
    LazyColumn(
      modifier = Modifier.scrollbar(listState, contentPadding),
      state = listState,
      contentPadding = padding,
      verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
    ) {
      items(schedules, key = { it.id.value }) { schedule ->
        SwipeableListSchedulesItem(
          modifier = Modifier.animateItem(),
          schedule = schedule,
          query = query,
          isOpen = openId == schedule.id,
          onOpenChange = { open ->
            openId =
              when {
                open -> schedule.id
                openId == schedule.id -> null
                else -> openId
              }
          },
          onAction = onAction,
        )
      }
      item {
        // Room to scroll the last schedule out from under the FABs
        VerticalSpacer(FabClearance)
        BottomSpacing()
      }
    }
  }
}

@Composable
private fun ListSchedulesMenu(
  showSort: Boolean,
  onSort: () -> Unit,
  onSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.commonMenu,
      onClick = { expanded = true },
    )

    AktualDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      ListSchedulesMenuItems(
        showSort = showSort,
        onSort = {
          expanded = false
          onSort()
        },
        onSettings = {
          expanded = false
          onSettings()
        },
      )
    }
  }
}

@Composable
private fun ListSchedulesMenuItems(showSort: Boolean, onSort: () -> Unit, onSettings: () -> Unit) {
  if (showSort) {
    AktualDropdownMenuItem(
      text = Strings.commonSort,
      leadingIcon = MaterialIcons.Sort,
      onClick = onSort,
    )
  }
  AktualDropdownMenuItem(
    text = Strings.commonSettings,
    leadingIcon = AktualIcons.Cog,
    onClick = onSettings,
  )
}

@Composable
private fun ScheduleSort.Field.label(): String =
  when (this) {
    NextDate -> Strings.listSchedulesSortNextDate
    Name -> Strings.commonName
    Payee -> Strings.commonPayee
    Account -> Strings.commonAccount
    Amount -> Strings.commonAmount
    Status -> Strings.listSchedulesSortStatus
  }

@Preview
@Composable
private fun PreviewListSchedulesMenuItems(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    Column(Modifier.width(IntrinsicSize.Max).background(colors.menuBackground)) {
      ListSchedulesMenuItems(showSort = true, onSort = {}, onSettings = {})
    }
  }

@Preview
@Composable
private fun PreviewListSchedulesScaffold(
  @PreviewParameter(ListSchedulesProvider::class) params: ColorParams<ListSchedulesState>,
) =
  PreviewWithColorParams(params) {
    ListSchedulesScaffold(state = this, showCompleted = false, onAction = {})
  }

private class ListSchedulesProvider :
  ColorParamsProvider<ListSchedulesState>(
    "Success" to Success(schedules = persistentListOf(scheduleA, scheduleB), sort = Default),
    "Empty" to Empty,
    "Loading" to Loading,
    "Failure" to Failure("Some problem happened"),
  )

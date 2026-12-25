package aktual.budget.tags.ui.list

import aktual.budget.model.TagId
import aktual.budget.model.TagSort
import aktual.budget.tags.vm.list.Empty
import aktual.budget.tags.vm.list.Failure
import aktual.budget.tags.vm.list.ListTagsState
import aktual.budget.tags.vm.list.ListTagsViewModel
import aktual.budget.tags.vm.list.Loading
import aktual.budget.tags.vm.list.Success
import aktual.budget.tags.vm.list.TagItem
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Refresh
import aktual.core.icons.Tag
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.icons.material.Sort
import aktual.core.l10n.Strings
import aktual.core.nav.EditTagNavigator
import aktual.core.nav.TransactionsNavigator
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
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ScrollToTopOnNewQuery
import aktual.core.ui.SearchCornerFabs
import aktual.core.ui.SearchMessage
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableList

@Composable
internal fun ListTagsScreen(
  toEdit: EditTagNavigator,
  toTransactions: TransactionsNavigator,
  modifier: Modifier = Modifier,
  viewModel: ListTagsViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val showHidden by viewModel.showHidden.collectAsStateWithLifecycle()
  val query by viewModel.query.collectAsStateWithLifecycle()
  var isSearching by rememberSaveable { mutableStateOf(false) }
  val snackbars = LocalSnackbars.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        is Deleted -> snackbars.show { showDeleted(event, onUndo = viewModel::undoDelete) }
        is DeleteFailed -> snackbars.show { showDeleteFailed(event) }
        is RestoreFailed -> snackbars.show { showRestoreFailed(event) }
        is Hidden ->
          snackbars.show {
            showTagHidden(event, onUndo = { viewModel.setHidden(it, hidden = false) })
          }
        is VisibilityFailed -> snackbars.show { showVisibilityFailed(event) }
      }
    }
  }

  ListTagsScaffold(
    modifier = modifier,
    state = state,
    showHidden = showHidden,
    isSearching = isSearching,
    query = query,
    onAction = { action ->
      when (action) {
        Retry -> viewModel.retry()
        OpenSearch -> isSearching = true
        CloseSearch -> {
          isSearching = false
          viewModel.setQuery("")
        }
        is SetQuery -> viewModel.setQuery(action.query)
        CreateTag -> toEdit()
        is EditTag -> toEdit(action.id)
        is DeleteTag -> viewModel.delete(action.id)
        is ViewTransactions -> toTransactions(action.id)
        is SetSort -> viewModel.setSort(action.sort)
        is SetHidden -> viewModel.setHidden(action.item, action.hidden)
        is SetShowHidden -> viewModel.setShowHidden(action.show)
      }
    },
  )
}

@Composable
private fun ListTagsScaffold(
  state: ListTagsState,
  onAction: OnAction<ListTagsAction>,
  modifier: Modifier = Modifier,
  showHidden: Boolean = false,
  isSearching: Boolean = false,
  query: String = "",
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  val successState = state as? Success

  if (isSearching) HideKeyboardOnScroll(listState)
  ScrollToTopOnNewQuery(listState, successState?.query)
  var showSortDialog by remember { mutableStateOf(false) }

  if (showSortDialog) {
    val sort = successState?.sort ?: Default
    SortDialog(
      fields = TagSort.Field.Entries,
      field = sort.field,
      direction = sort.direction,
      fieldLabel = { it.label() },
      onConfirm = { field, direction ->
        onAction(SetSort(TagSort(field, direction)))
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
        title = { Text(text = Strings.commonTags) },
        actions = {
          // also shown when empty, since hiding every tag leaves the list empty
          if (successState != null || state == Empty) {
            ListTagsMenu(
              showSort = successState != null,
              showHidden = showHidden,
              onSort = { showSortDialog = true },
              onShowHiddenChange = { onAction(SetShowHidden(it)) },
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      Box(
        modifier =
          Modifier.padding(horizontal = Dimens.ScreenPadding)
            .hazedTopBarContent(hazeState, innerPadding),
        contentAlignment = Center,
      ) {
        ListTagsContent(
          state = state,
          onAction = onAction,
          listState = listState,
          padding = hazedTopBarContentPadding(hazeState, innerPadding),
        )
      }

      val isExpanded = listState.isScrollingUp()
      SearchCornerFabs(
        isSearching = isSearching,
        query = query,
        contentDescription = Strings.commonSearch,
        placeholder = Strings.tagsSearchPlaceholder,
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
            onClick = { onAction(CreateTag) },
          )
        },
      )
    }
  }
}

@Composable
private fun ListTagsContent(
  state: ListTagsState,
  onAction: OnAction<ListTagsAction>,
  listState: LazyListState,
  padding: PaddingValues,
) {
  when (state) {
    Loading ->
      Column(
        modifier = Modifier.fillMaxSize().limitContentWidth(ListMaxWidth).padding(padding),
        verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
      ) {
        repeat(ListTagsDS.SHIMMER_ITEMS) { ShimmerTagItem() }
      }

    is Failure ->
      FailureScreen(
        title = Strings.tagsFailurePrefix,
        reason = state.cause ?: Strings.commonUnknownCause,
        action =
          FailureAction(
            text = { Strings.commonRetry },
            icon = AktualIcons.Refresh,
            onClick = { onAction(Retry) },
          ),
      )

    Empty ->
      FailureScreen(
        title = Strings.tagsEmpty,
        reason = null,
        icon = AktualIcons.Tag,
        tone = Neutral,
        action =
          FailureAction(
            text = { Strings.commonCreateTag },
            icon = AktualIcons.Add,
            onClick = { onAction(CreateTag) },
          ),
      )

    is Success ->
      if (state.tags.isEmpty()) {
        SearchMessage(
          icon = MaterialIcons.SearchOff,
          text = Strings.tagsSearchNoResults(state.query),
        )
      } else {
        TagsList(
          tags = state.tags,
          query = state.query,
          listState = listState,
          contentPadding = padding,
          onAction = onAction,
        )
      }
  }
}

@Composable
private fun TagsList(
  tags: ImmutableList<TagItem>,
  query: String,
  listState: LazyListState,
  contentPadding: PaddingValues,
  onAction: OnAction<ListTagsAction>,
  modifier: Modifier = Modifier,
) {
  // only one row may be swiped open at a time - opening another closes the previous one
  var openTagId by remember { mutableStateOf<TagId?>(null) }

  LimitedWidthBox(modifier = modifier.fillMaxSize(), contentPadding = contentPadding) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().scrollbar(listState, contentPadding),
      state = listState,
      contentPadding = padding,
      verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
    ) {
      items(tags, key = { it.id.value }) { tag ->
        TagItem(
          modifier = Modifier.animateItem(),
          tag = tag,
          query = query,
          isOpen = openTagId == tag.id,
          onOpenChange = { open ->
            openTagId =
              when {
                open -> tag.id
                openTagId == tag.id -> null
                else -> openTagId
              }
          },
          onAction = onAction,
        )
      }

      item {
        // Room to scroll the last tag out from under the FABs
        VerticalSpacer(FabClearance)
        BottomSpacing()
      }
    }
  }
}

@Composable
private fun ListTagsMenu(
  showSort: Boolean,
  showHidden: Boolean,
  onSort: () -> Unit,
  onShowHiddenChange: (Boolean) -> Unit,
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
      ListTagsMenuItems(
        showSort = showSort,
        showHidden = showHidden,
        onSort = {
          expanded = false
          onSort()
        },
        onShowHiddenChange = { show ->
          expanded = false
          onShowHiddenChange(show)
        },
      )
    }
  }
}

@Composable
private fun ListTagsMenuItems(
  showSort: Boolean,
  showHidden: Boolean,
  onSort: () -> Unit,
  onShowHiddenChange: (Boolean) -> Unit,
) {
  if (showSort) {
    AktualDropdownMenuItem(
      text = Strings.commonSort,
      leadingIcon = MaterialIcons.Sort,
      onClick = onSort,
    )
  }
  AktualDropdownMenuItem(
    text = if (showHidden) Strings.tagsDontShowHidden else Strings.tagsShowHidden,
    leadingIcon = if (showHidden) AktualIcons.ViewHide else AktualIcons.ViewShow,
    onClick = { onShowHiddenChange(!showHidden) },
  )
}

@Composable
private fun TagSort.Field.label(): String =
  when (this) {
    Name -> Strings.commonName
    Usage -> Strings.tagsSortFieldUsage
  }

private class ListTagsStateProvider :
  ColorParamsProvider<ListTagsState>(
    "Success" to Success(tags = TagsPreview.all, sort = Default),
    "Empty" to Empty,
    "Loading" to Loading,
    "Failure" to Failure("Database connection lost"),
  )

@Preview
@Composable
private fun PreviewListTagsMenuItems(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    Column(Modifier.width(IntrinsicSize.Max).background(colors.menuBackground)) {
      ListTagsMenuItems(
        showSort = true,
        showHidden = false,
        onSort = {},
        onShowHiddenChange = {},
      )
    }
  }

@PortraitPreview
@Composable
private fun PreviewListTagsScaffold(
  @PreviewParameter(ListTagsStateProvider::class) params: ColorParams<ListTagsState>,
) = PreviewWithColorParams(params) { ListTagsScaffold(state = this, onAction = {}) }

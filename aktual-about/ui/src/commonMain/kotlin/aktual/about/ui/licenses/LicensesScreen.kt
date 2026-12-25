package aktual.about.ui.licenses

import aktual.about.vm.LicenseSorting
import aktual.about.vm.LicensesState
import aktual.about.vm.LicensesViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.icons.material.Sort
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.HideKeyboardOnScroll
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ScrollToTopOnNewQuery
import aktual.core.ui.SearchCornerFabs
import aktual.core.ui.SearchMessage
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
fun LicensesScreen(
  back: BackNavigator,
  viewModel: LicensesViewModel = metroViewModel(),
) {
  val uriHandler = LocalUriHandler.current
  val licensesState by viewModel.licensesState.collectAsStateWithLifecycle()
  val sorting by viewModel.sorting.collectAsStateWithLifecycle()
  val query by viewModel.query.collectAsStateWithLifecycle()
  var showSortSheet by remember { mutableStateOf(false) }
  var isSearching by rememberSaveable { mutableStateOf(false) }

  LicensesScaffold(
    state = licensesState,
    sorting = sorting,
    showSortSheet = showSortSheet,
    isSearching = isSearching,
    query = query,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        Reload -> viewModel.load()
        OpenSearch -> isSearching = true
        CloseSearch -> {
          isSearching = false
          viewModel.setQuery("")
        }
        is SetQuery -> viewModel.setQuery(action.query)
        ShowSortSheet -> showSortSheet = true
        DismissSortSheet -> showSortSheet = false
        is SetSorting -> viewModel.setSorting(action.sorting)
        is LaunchUrl -> uriHandler.openUri(action.url)
      }
    },
  )
}

@Composable
private fun LicensesScaffold(
  state: LicensesState,
  sorting: LicenseSorting,
  showSortSheet: Boolean,
  onAction: OnAction<LicensesAction>,
  isSearching: Boolean = false,
  query: String = "",
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  val sheetState = rememberBottomSheetState(initialValue = Hidden)
  val loaded = state as? Loaded

  if (isSearching) HideKeyboardOnScroll(listState)
  ScrollToTopOnNewQuery(listState, loaded?.query)

  Scaffold(
    modifier = Modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.licensesToolbarTitle, maxLines = 1, overflow = Ellipsis) },
        actions = {
          // Always there so the title doesn't shift once the list loads
          AktualIconButton(
            imageVector = MaterialIcons.Sort,
            contentDescription = Strings.licensesToolbarSort,
            isEnabled = loaded != null,
            onClick = { onAction(ShowSortSheet) },
          )
        },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()
      LicensesContent(
        modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
        state = state,
        contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
        listState = listState,
        onAction = onAction,
      )

      SearchCornerFabs(
        isSearching = isSearching,
        query = query,
        contentDescription = Strings.commonSearch,
        placeholder = Strings.licensesSearchPlaceholder,
        onOpenSearch = { onAction(OpenSearch) },
        onCloseSearch = { onAction(CloseSearch) },
        onQueryChange = { onAction(SetQuery(it)) },
        isSearchVisible = loaded != null,
        isFaded = !listState.isScrollingUp(),
      )
    }
  }

  if (state is Loaded && showSortSheet) {
    LicenseSortingBottomSheet(sorting, onAction, sheetState)
  }
}

@Composable
private fun LicensesContent(
  state: LicensesState,
  contentPadding: PaddingValues,
  listState: LazyListState,
  onAction: OnAction<LicensesAction>,
  modifier: Modifier = Modifier,
) =
  when (state) {
    Loading -> LoadingContent(contentPadding, modifier)
    NoneFound -> NoneFoundContent(modifier)
    is Loaded ->
      if (state.artifacts.isEmpty()) {
        SearchMessage(
          modifier = modifier.padding(contentPadding),
          icon = MaterialIcons.SearchOff,
          text = Strings.licensesSearchNoResults(state.query),
        )
      } else {
        ArtifactList(state, contentPadding, listState, onAction, modifier)
      }
    is Failure -> ErrorContent(state.errorMessage, onAction, modifier)
  }

@Composable
private fun LoadingContent(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .limitContentWidth(ListMaxWidth)
        .padding(horizontal = Dimens.Medium)
        .padding(contentPadding),
    verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    val shimmer = rememberShimmer(Window)
    repeat(times = 10) { ShimmerArtifactItem(shimmer) }
  }
}

@Composable
private fun NoneFoundContent(modifier: Modifier = Modifier) {
  FailureScreen(
    modifier = modifier,
    title = Strings.commonError,
    reason = Strings.licensesNoneFound,
    action = null,
  )
}

@Composable
private fun ArtifactList(
  state: LicensesState.Loaded,
  contentPadding: PaddingValues,
  listState: LazyListState,
  onAction: OnAction<LicensesAction>,
  modifier: Modifier = Modifier,
) {
  LimitedWidthBox(modifier = modifier.fillMaxSize(), contentPadding = contentPadding) { padding ->
    LazyColumn(
      modifier =
        Modifier.fillMaxSize()
          .padding(horizontal = Dimens.Medium)
          .scrollbar(listState, contentPadding),
      contentPadding = padding,
      state = listState,
      verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
    ) {
      items(state.artifacts, key = { it.id }) { artifact ->
        ArtifactItem(
          modifier = Modifier.animateItem(),
          artifact = artifact,
          onLaunchUrl = { onAction(LaunchUrl(it)) },
          query = state.query,
        )
      }

      item {
        Column {
          VerticalSpacer(FabClearance)
          BottomSpacing()
        }
      }
    }
  }
}

@Composable
private fun ErrorContent(
  errorMessage: String,
  onAction: OnAction<LicensesAction>,
  modifier: Modifier = Modifier,
) {
  FailureScreen(
    modifier = modifier,
    title = Strings.commonError,
    reason = Strings.licensesFailed(errorMessage),
    action =
      FailureAction(
        text = { Strings.commonRetry },
        onClick = { onAction(Reload) },
        icon = AktualIcons.Refresh,
      ),
  )
}

@PortraitPreview
@Composable
private fun PreviewLicenses(
  @PreviewParameter(LicensesParamsProvider::class) params: ColorParams<LicensesState>,
) {
  PreviewWithColorParams(params) {
    LicensesScaffold(state = this, sorting = ByArtifact, showSortSheet = false, onAction = {})
  }
}

private val LOADED_STATE =
  LicensesState.Loaded(
    List(size = 5) { i ->
        // Distinct versions, since the list is keyed by artifact ID
        listOf(MoleculeRuntime, ComposeMaterialRipple, FragmentKtx, Slf4jApi).map {
          it.copy(version = "${it.version}-$i")
        }
      }
      .flatten()
      .toImmutableList(),
  )

private class LicensesParamsProvider :
  ColorParamsProvider<LicensesState>(
    "Failure" to
      LicensesState.Failure("Something broke lol! Here's some more shite to show how it looks"),
    "None found" to NoneFound,
    "Loading" to Loading,
    "Loaded" to LOADED_STATE,
    "Search match" to LicensesState.Loaded(persistentListOf(MoleculeRuntime), query = "molecule"),
    "Search no match" to LicensesState.Loaded(persistentListOf(), query = "xyz"),
  )

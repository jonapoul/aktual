package aktual.about.ui.licenses

import aktual.about.model.ArtifactDetail
import aktual.about.vm.LicenseSorting
import aktual.about.vm.LicensesState
import aktual.about.vm.LicensesViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.icons.SearchAlternate
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Sort
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.SearchLicensesNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
fun LicensesScreen(
  back: BackNavigator,
  toSearch: SearchLicensesNavigator,
  viewModel: LicensesViewModel = metroViewModel(),
) {
  val uriHandler = LocalUriHandler.current
  val licensesState by viewModel.licensesState.collectAsStateWithLifecycle()
  val sorting by viewModel.sorting.collectAsStateWithLifecycle()
  var showSortSheet by remember { mutableStateOf(false) }

  LicensesScaffold(
    state = licensesState,
    sorting = sorting,
    showSortSheet = showSortSheet,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        Reload -> viewModel.load()
        OpenSearch -> toSearch()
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
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  val sheetState = rememberBottomSheetState(initialValue = Hidden)

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.licensesToolbarTitle, maxLines = 1, overflow = Ellipsis) },
        actions = {
          if (state is Loaded) {
            AktualIconButton(
              imageVector = AktualIcons.SearchAlternate,
              contentDescription = Strings.commonSearch,
              onClick = { onAction(OpenSearch) },
            )
            AktualIconButton(
              imageVector = MaterialIcons.Sort,
              contentDescription = Strings.licensesToolbarSort,
              onClick = { onAction(ShowSortSheet) },
            )
          }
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
    is Loaded -> ArtifactList(state.artifacts, contentPadding, listState, onAction, modifier)
    is Failure -> ErrorContent(state.errorMessage, onAction, modifier)
  }

@Composable
private fun LoadingContent(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxSize().padding(horizontal = Dimens.Medium).padding(contentPadding),
    verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    repeat(times = 10) { ShimmerArtifactItem() }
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
  artifacts: ImmutableList<ArtifactDetail>,
  contentPadding: PaddingValues,
  listState: LazyListState,
  onAction: OnAction<LicensesAction>,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier =
      modifier
        .fillMaxSize()
        .padding(horizontal = Dimens.Medium)
        .scrollbar(listState, contentPadding),
    contentPadding = contentPadding,
    state = listState,
    verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    items(artifacts, key = { it.id }) { artifact ->
      ArtifactItem(
        modifier = Modifier.animateItem(),
        artifact = artifact,
        onLaunchUrl = { onAction(LaunchUrl(it)) },
      )
    }

    item { BottomSpacing() }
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
    LicensesState.Failure("Something broke lol! Here's some more shite to show how it looks"),
    NoneFound,
    Loading,
    LOADED_STATE,
  )

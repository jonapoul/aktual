package aktual.budget.rules.ui.list

import aktual.budget.model.PayeeId
import aktual.budget.model.RuleId
import aktual.budget.rules.domain.Rule
import aktual.budget.rules.ui.LocalNameFetcher
import aktual.budget.rules.ui.PreviewRule1
import aktual.budget.rules.ui.PreviewRule2
import aktual.budget.rules.vm.list.ListRulesState
import aktual.budget.rules.vm.list.ListRulesState.Empty
import aktual.budget.rules.vm.list.ListRulesState.Failure
import aktual.budget.rules.vm.list.ListRulesState.Loading
import aktual.budget.rules.vm.list.ListRulesState.Success
import aktual.budget.rules.vm.list.ListRulesViewModel
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Delete
import aktual.core.icons.Refresh
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Rule
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.nav.EditRuleNavigator
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.Chip
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.HideKeyboardOnScroll
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ScrollToTopOnNewQuery
import aktual.core.ui.SearchCornerFabs
import aktual.core.ui.SearchMessage
import aktual.core.ui.StuckHeaders
import aktual.core.ui.VerticalSpacer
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
fun ListRulesScreen(
  payee: PayeeId?,
  editRule: EditRuleNavigator,
  modifier: Modifier = Modifier,
  viewModel: ListRulesViewModel = metroViewModel(payee),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val query by viewModel.query.collectAsStateWithLifecycle()
  val payeeName by viewModel.payeeName.collectAsStateWithLifecycle()
  var isSearching by rememberSaveable { mutableStateOf(false) }
  val uriHandler = LocalUriHandler.current
  val snackbars = LocalSnackbars.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      snackbars.show { showEvent(event, onUndo = viewModel::undoDelete) }
    }
  }

  CompositionLocalProvider(LocalNameFetcher provides viewModel.nameFetcher) {
    ListRulesScaffold(
      modifier = modifier,
      state = state,
      isSearching = isSearching,
      query = query,
      payeeName = payeeName,
      onAction = { action ->
        when (action) {
          Retry -> viewModel.retry()
          CreateNew -> editRule()
          OpenSearch -> isSearching = true
          CloseSearch -> {
            isSearching = false
            viewModel.setQuery("")
          }
          ClearPayee -> viewModel.clearPayee()
          is SetQuery -> viewModel.setQuery(action.query)
          is Delete -> viewModel.delete(action.id)
          is Edit -> editRule(action.id)
          is OpenUrl -> uriHandler.openUri(action.url)
        }
      },
    )
  }
}

@Composable
private fun metroViewModel(payee: PayeeId?) =
  assistedMetroViewModel<ListRulesViewModel, ListRulesViewModel.Factory>(
    key = payee.toString(),
    createViewModel = { extras -> create(payee, extras.createSavedStateHandle()) },
  )

@Composable
internal fun ListRulesScaffold(
  state: ListRulesState,
  onAction: OnAction<ListRulesAction>,
  modifier: Modifier = Modifier,
  isSearching: Boolean = false,
  query: String = "",
  payeeName: String? = null,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  if (isSearching) HideKeyboardOnScroll(listState)
  ScrollToTopOnNewQuery(listState, (state as? Success)?.query)

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavDrawerOrBackIconButton() },
        title = { Text(Strings.commonRules) },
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
        ListRulesContent(
          state = state,
          payeeName = payeeName,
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
        placeholder = Strings.rulesSearchPlaceholder,
        onOpenSearch = { onAction(OpenSearch) },
        onCloseSearch = { onAction(CloseSearch) },
        onQueryChange = { onAction(SetQuery(it)) },
        isSearchVisible = state is Success,
        isFaded = !isExpanded,
        end = {
          AktualFab(
            text = Strings.commonCreate,
            icon = AktualIcons.Add,
            isVisible = state is Success,
            isExpanded = isExpanded,
            onClick = { onAction(CreateNew) },
          )
        },
      )
    }
  }
}

@Composable
private fun ListRulesContent(
  state: ListRulesState,
  payeeName: String?,
  contentPadding: PaddingValues,
  onAction: OnAction<ListRulesAction>,
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.Top,
    horizontalAlignment = CenterHorizontally,
  ) {
    when (state) {
      is Loading -> {
        Column(
          modifier = Modifier.limitContentWidth(RulesMaxWidth),
          verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
        ) {
          VerticalSpacer(contentPadding.calculateTopPadding())
          repeat(times = 10) { ShimmerListRulesItem() }
        }
      }

      is Failure -> {
        FailureScreen(
          title = Strings.rulesFailurePrefix,
          reason = state.cause ?: Strings.commonUnknownCause,
          action =
            FailureAction(
              text = { Strings.commonRetry },
              icon = AktualIcons.Refresh,
              onClick = { onAction(Retry) },
            ),
        )
      }

      is Empty -> {
        FailureScreen(
          title = Strings.rulesEmpty,
          icon = MaterialIcons.Rule,
          tone = Neutral,
          reason = null,
          action =
            FailureAction(
              text = { Strings.commonCreateNew },
              icon = AktualIcons.Add,
              onClick = { onAction(CreateNew) },
            ),
        )
      }

      is Success -> {
        ContentSuccess(
          rules = state.rules,
          query = state.query,
          payeeName = payeeName,
          listState = listState,
          contentPadding = contentPadding,
          onAction = onAction,
        )
      }
    }

    BottomSpacing()
  }
}

@Composable
private fun ContentSuccess(
  rules: ImmutableList<Rule>,
  query: String,
  payeeName: String?,
  contentPadding: PaddingValues,
  onAction: OnAction<ListRulesAction>,
  modifier: Modifier = Modifier,
  listState: LazyListState = rememberLazyListState(),
) {
  // only one row may be swiped open at a time - opening another closes the previous one
  var openId by remember { mutableStateOf<RuleId?>(null) }
  val topPadding = contentPadding.calculateTopPadding()
  val stuck = remember(listState, topPadding) { StuckHeaders(listState, topPadding) }

  // Pass the top inset as the LazyColumn's contentPadding (not Modifier.padding) so items rest
  // below the bar but scroll up *behind* it, which is what reveals the haze.
  LimitedWidthBox(modifier = modifier, contentPadding = contentPadding, maxWidth = RulesMaxWidth) {
    padding ->
    LazyColumn(
      modifier = Modifier.scrollbar(listState, contentPadding),
      state = listState,
      contentPadding = padding,
      verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
    ) {
      item(key = "notice") {
        NoticeBanner(
          text = rulesHeaderText(),
          onClick = { onAction(OpenUrl(LEARN_MORE_URL)) },
        )
      }

      if (payeeName != null) {
        item(key = "payee") {
          Chip(
            text = payeeName,
            trailingIcon = AktualIcons.Delete,
            trailingIconDescription = Strings.rulesSearchPayeeRemove(payeeName),
            onClick = { onAction(ClearPayee) },
          )
        }
      }

      if (rules.isEmpty()) {
        item(key = "no-results") {
          SearchMessage(
            icon = MaterialIcons.SearchOff,
            text =
              if (query.isEmpty()) {
                Strings.rulesSearchPayeeNoResults
              } else {
                Strings.rulesSearchNoResults(query)
              },
          )
        }
      }

      ruleSections(rules, stuck) { rule ->
        ListRulesItem(
          modifier = Modifier.animateItem(),
          rule = rule,
          query = query,
          isOpen = openId == rule.id,
          onOpenChange = { open ->
            openId =
              when {
                open -> rule.id
                openId == rule.id -> null
                else -> openId
              }
          },
          onAction = onAction,
        )
      }

      item {
        // Room to scroll the last rule out from under the create button
        VerticalSpacer(FabClearance)
        BottomSpacing()
      }
    }
  }
}

@Composable internal expect fun rulesHeaderText(): String

private const val LEARN_MORE_URL = "https://actualbudget.org/docs/budgeting/rules/"

// Wider than other lists, since wide rows show conditions and actions side by side
private val RulesMaxWidth = 1200.dp

@PortraitPreview
@Composable
private fun PreviewListRulesScaffold(
  @PreviewParameter(ListRulesStateProvider::class) params: ColorParams<ListRulesStateParams>,
) =
  PreviewWithColorParams(params) {
    ListRulesScaffold(state = state, onAction = {})
  }

private data class ListRulesStateParams(val state: ListRulesState)

private class ListRulesStateProvider :
  ColorParamsProvider<ListRulesStateParams>(
    "Success" to
      ListRulesStateParams(
        Success(
          persistentListOf(
            PreviewRule1.copy(id = RuleId("pre"), stage = Pre),
            PreviewRule1,
            PreviewRule2,
          ),
        ),
      ),
    "Loading" to ListRulesStateParams(Loading),
    "Empty" to ListRulesStateParams(Empty),
    "Failure" to ListRulesStateParams(Failure("Something broke")),
  )

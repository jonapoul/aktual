package aktual.budget.list.ui

import aktual.budget.list.vm.CreateBudgetState
import aktual.budget.list.vm.ImportBudgetState
import aktual.budget.list.vm.ListBudgetsEvent
import aktual.budget.list.vm.ListBudgetsState
import aktual.budget.list.vm.ListBudgetsViewModel
import aktual.budget.model.Budget
import aktual.budget.model.directoryId
import aktual.budget.sync.components.SyncBudgetSheet
import aktual.core.icons.AktualIcons
import aktual.core.icons.CloudWarning
import aktual.core.icons.Refresh
import aktual.core.l10n.Strings
import aktual.core.model.ServerUrl
import aktual.core.model.UserId
import aktual.core.nav.BudgetNavRailNavigator
import aktual.core.nav.ChangePasswordNavigator
import aktual.core.nav.InfoNavigator
import aktual.core.nav.MetricsNavigator
import aktual.core.nav.ServerUrlNavigator
import aktual.core.nav.SettingsNavigator
import aktual.core.nav.SignOutNavigator
import aktual.core.nav.UsersNavigator
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureCard
import aktual.core.ui.HazedPullToRefreshBox
import aktual.core.ui.HideKeyboardOnScroll
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ScrollToTopOnNewQuery
import aktual.core.ui.SearchCornerFabs
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberFilePicker
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import java.io.InputStream
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet

@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
fun ListBudgetsScreen(
  toInfo: InfoNavigator,
  toChangePassword: ChangePasswordNavigator,
  toSettings: SettingsNavigator,
  toMetrics: MetricsNavigator,
  toUsers: UsersNavigator,
  logOut: ServerUrlNavigator,
  signOut: SignOutNavigator,
  toBudget: BudgetNavRailNavigator,
  viewModel: ListBudgetsViewModel = metroViewModel(),
) {
  val uriHandler = LocalUriHandler.current
  val serverUrl by viewModel.serverUrl.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val canChangePassword by viewModel.canChangePassword.collectAsStateWithLifecycle()
  val canManageUsers by viewModel.canManageUsers.collectAsStateWithLifecycle()
  val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
  val passwordNeedsUpgrade by viewModel.passwordNeedsUpgrade.collectAsStateWithLifecycle()
  val userName by viewModel.userName.collectAsStateWithLifecycle()
  val query by viewModel.query.collectAsStateWithLifecycle()
  var isSearching by rememberSaveable { mutableStateOf(false) }
  val serverName = serverUrl?.baseUrl.orEmpty()

  var budgetToSync by remember { mutableStateOf<ListBudgetsEvent.ShowSyncSheet?>(null) }
  var showImport by remember { mutableStateOf(false) }
  var showCreate by remember { mutableStateOf(false) }

  LaunchedEffect(viewModel.event) {
    viewModel.event.collect { event ->
      when (event) {
        NavToBudget -> {
          showImport = false
          showCreate = false
          toBudget()
        }
        ListBudgetsEvent.LogOut -> logOut()
        ListBudgetsEvent.SignOut -> signOut()
        is ShowSyncSheet -> budgetToSync = event
      }
    }
  }

  var budgetToDelete by remember { mutableStateOf<Budget?>(null) }
  val deletingState by viewModel.deletingState.collectAsStateWithLifecycle()
  budgetToDelete?.let { budget ->
    DeleteBudgetSheet(
      budget = budget,
      serverName = serverName,
      deletingState = deletingState,
      onDelete = { target ->
        if (target == Remote && budget is Cloud) {
          viewModel.deleteRemote(budget)
        } else {
          viewModel.deleteLocal(budget.directoryId)
        }
      },
      onDismiss = {
        budgetToDelete = null
        viewModel.clearDeletingState()
      },
    )
  }

  LaunchedEffect(Unit) {
    viewModel.closeDialog.collect { closeDialog ->
      if (closeDialog) {
        budgetToDelete = null
      }
    }
  }

  val importState by viewModel.importState.collectAsStateWithLifecycle()
  ImportBudget(
    isOpen = showImport,
    state = importState,
    onImport = viewModel::importZip,
    onDismiss = {
      showImport = false
      viewModel.clearImportFailure()
    },
  )

  val createState by viewModel.createState.collectAsStateWithLifecycle()
  if (showCreate) {
    CreateBudget(
      state = createState,
      listState = state,
      onCreate = viewModel::createBudget,
      onOpenCreate = viewModel::openCreatedBudget,
      onDismiss = {
        showCreate = false
        viewModel.clearCreateFailure()
      },
    )
  }

  budgetToSync?.let { sync ->
    SyncBudgetSheet(
      budgetId = sync.id,
      budgetName = sync.name,
      serverUrl = serverUrl,
      onSyncComplete = { viewModel.onSyncComplete(sync.id) },
      onDismissRequest = { budgetToSync = null },
    )
  }

  ListBudgetsScaffold(
    state = state,
    serverName = serverName,
    userName = userName,
    isSearching = isSearching,
    query = query,
    currentUserId = currentUserId,
    canChangePassword = canChangePassword,
    canManageUsers = canManageUsers,
    passwordNeedsUpgrade = passwordNeedsUpgrade,
    onAction = { action ->
      when (action) {
        CreateBudget -> {
          viewModel.clearCreateFailure()
          showCreate = true
        }
        ImportBudget -> {
          viewModel.clearImportFailure()
          showImport = true
        }
        LogOut -> viewModel.logOut()
        ChangePassword -> toChangePassword()
        OpenAbout -> toInfo()
        OpenSettings -> toSettings()
        OpenServerMetrics -> toMetrics()
        OpenUsers -> toUsers()
        SignOut -> viewModel.signOut()
        OpenInBrowser -> serverUrl?.openIn(uriHandler)
        Reload -> viewModel.retry()
        OpenSearch -> isSearching = true
        CloseSearch -> {
          isSearching = false
          viewModel.setQuery("")
        }
        is SetQuery -> viewModel.setQuery(action.query)
        is Delete -> budgetToDelete = action.budget
        is Open -> viewModel.openBudget(action.budget)
        is Redownload -> viewModel.redownload(action.budget)
      }
    },
  )
}

@Composable
private fun CreateBudget(
  state: CreateBudgetState,
  listState: ListBudgetsState,
  onCreate: (name: String, syncWithServer: Boolean) -> Unit,
  onOpenCreate: () -> Unit,
  onDismiss: () -> Unit,
) {
  val existingNames =
    remember(listState) {
      val budgets = (listState as? Success)?.budgets.orEmpty()
      budgets.mapTo(mutableSetOf()) { it.name }.toImmutableSet()
    }
  CreateBudgetDialog(
    state = state,
    existingNames = existingNames,
    onCreate = onCreate,
    onOpenCreate = onOpenCreate,
    onDismiss = onDismiss,
  )
}

@Composable
private fun ImportBudget(
  isOpen: Boolean,
  state: ImportBudgetState,
  onImport: (open: () -> InputStream) -> Unit,
  onDismiss: () -> Unit,
) {
  val filePicker =
    rememberFilePicker(
      mimeTypes = ZIP_MIME_TYPES,
      extension = "zip",
      title = Strings.commonImportBudget,
      onPick = onImport,
    )
  if (isOpen) {
    ImportBudgetDialog(state = state, onSelectFile = filePicker::pick, onDismiss = onDismiss)
  }
}

// Some file managers label zips with the legacy or generic types
private val ZIP_MIME_TYPES =
  persistentListOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

private fun ServerUrl.openIn(uriHandler: UriHandler) = uriHandler.openUri(toString())

@Composable
internal fun ListBudgetsScaffold(
  state: ListBudgetsState,
  onAction: OnAction<ListBudgetsAction>,
  serverName: String = "",
  userName: String? = null,
  isSearching: Boolean = false,
  query: String = "",
  currentUserId: UserId? = null,
  canChangePassword: Boolean = false,
  canManageUsers: Boolean = false,
  passwordNeedsUpgrade: Boolean = false,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  val successState = state as? Success
  if (isSearching) HideKeyboardOnScroll(listState)
  ScrollToTopOnNewQuery(listState, successState?.query)

  Scaffold(
    modifier = Modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        title = { ScaffoldTitle() },
        actions = {
          TopBarActions(canChangePassword, canManageUsers, passwordNeedsUpgrade, onAction)
        },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      HazedPullToRefreshBox(
        modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
        onRefresh = { onAction(Reload) },
        isRefreshing = state is Loading,
        contentAlignment = Center,
        hazeState = hazeState,
        innerPadding = innerPadding,
      ) { padding ->
        StateContent(
          state = state,
          serverName = serverName,
          userName = userName,
          currentUserId = currentUserId,
          onAction = onAction,
          listState = listState,
          contentPadding = padding,
        )
      }

      // The empty state has its own create and import buttons
      SearchCornerFabs(
        isSearching = isSearching,
        query = query,
        contentDescription = Strings.commonSearch,
        placeholder = Strings.listBudgetsSearchPlaceholder,
        onOpenSearch = { onAction(OpenSearch) },
        onCloseSearch = { onAction(CloseSearch) },
        onQueryChange = { onAction(SetQuery(it)) },
        isSearchVisible = successState?.canSearch == true,
        isFaded = !listState.isScrollingUp(),
        end = {
          AddBudgetFab(
            isVisible = successState != null && successState.budgets.isNotEmpty(),
            isExpanded = listState.isScrollingUp(),
            onAction = onAction,
          )
        },
      )
    }
  }
}

@Composable
private fun ScaffoldTitle() {
  Text(
    text = Strings.commonBudgets,
    maxLines = 1,
    overflow = Ellipsis,
  )
}

@Composable
private fun StateContent(
  state: ListBudgetsState,
  serverName: String,
  userName: String?,
  currentUserId: UserId?,
  onAction: OnAction<ListBudgetsAction>,
  listState: LazyListState,
  contentPadding: PaddingValues,
) {
  if (state is Success && state.budgets.isNotEmpty()) {
    // LazyColumn fills the box behind the top bar, with top contentPadding so items can scroll
    // under it
    ContentSuccess(
      state = state,
      serverName = serverName,
      userName = userName,
      currentUserId = currentUserId,
      listState = listState,
      contentPadding = contentPadding,
      onAction = onAction,
    )
  } else {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScrollWithBar(rememberScrollState(), contentPadding)
          .limitContentWidth(ListMaxWidth)
          .padding(contentPadding),
      verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
    ) {
      // Switching server stays reachable when the list can't load
      AccountChip(serverName = serverName, userName = userName, onAction = onAction)

      when (state) {
        is Loading -> ShimmerBudgetList(state.numLoadingItems)

        // The column already scrolls, and FailureScreen's own scroll can't nest in it
        is Failure ->
          FailureCard(
            title = Strings.budgetFailureMessage,
            icon = AktualIcons.CloudWarning,
            reason = state.reason ?: Strings.budgetFailureDefaultMessage,
            action =
              FailureAction(
                text = { Strings.commonRetry },
                onClick = { onAction(Reload) },
                icon = AktualIcons.Refresh,
              ),
          )

        is Success -> ContentEmpty(serverName = serverName, onAction = onAction)
      }

      BottomSpacing()
    }
  }
}

@PortraitPreview
@Composable
private fun PreviewListBudgetsScaffold(
  @PreviewParameter(ListBudgetsScaffoldProvider::class) params: ColorParams<ListBudgetsState>,
) =
  PreviewWithColorParams(params) {
    ListBudgetsScaffold(
      state = this,
      serverName = "budget.example.com",
      userName = "Jon",
      onAction = {},
    )
  }

private class ListBudgetsScaffoldProvider :
  ColorParamsProvider<ListBudgetsState>(
    "Success" to PreviewSuccessState,
    "Empty" to ListBudgetsState.Success(persistentListOf(), persistentListOf(), persistentListOf()),
    "Loading" to ListBudgetsState.Loading(numLoadingItems = 3),
    "Failure" to ListBudgetsState.Failure(reason = "Something broke lol"),
  )

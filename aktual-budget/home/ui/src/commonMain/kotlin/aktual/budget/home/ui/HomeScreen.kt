package aktual.budget.home.ui

import aktual.budget.accounts.components.AddAccountSheet
import aktual.budget.accounts.components.addAccount
import aktual.budget.home.vm.AccountsCardState
import aktual.budget.home.vm.HomeCardType
import aktual.budget.home.vm.HomeState
import aktual.budget.home.vm.HomeViewModel
import aktual.budget.home.vm.RecentCardState
import aktual.budget.home.vm.UpcomingCardState
import aktual.core.icons.AktualIcons
import aktual.core.icons.Check
import aktual.core.icons.Pencil1
import aktual.core.l10n.Strings
import aktual.core.nav.BankSyncNavigator
import aktual.core.nav.BankSyncSettingsNavigator
import aktual.core.nav.CreateAccountNavigator
import aktual.core.nav.EditScheduleNavigator
import aktual.core.nav.EditTransactionNavigator
import aktual.core.nav.LinkBankAccountNavigator
import aktual.core.nav.ListSchedulesNavigator
import aktual.core.nav.ReportNavigator
import aktual.core.nav.TransactionsNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DesktopPreview
import aktual.core.ui.Dimens
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.TabletPreview
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.toImmutableList

// One branch per action, which is as simple as it gets
@Suppress("CyclomaticComplexMethod")
@Composable
internal fun HomeScreen(
  transactions: TransactionsNavigator,
  editTransaction: EditTransactionNavigator,
  bankSync: BankSyncNavigator,
  bankSyncSettings: BankSyncSettingsNavigator,
  createAccount: CreateAccountNavigator,
  linkBankAccount: LinkBankAccountNavigator,
  schedules: ListSchedulesNavigator,
  editSchedule: EditScheduleNavigator,
  report: ReportNavigator,
  modifier: Modifier = Modifier,
  viewModel: HomeViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  var showAddAccount by rememberSaveable { mutableStateOf(false) }

  HomeScaffold(
    state = state,
    onAction = { action ->
      when (action) {
        is OpenAccount -> transactions(action.id)
        is NewTransaction -> editTransaction.create(account = action.account)
        OpenBankSync -> bankSync()
        is SyncAccount -> viewModel.syncAccount(action.id)
        is ViewSynced -> transactions.synced(action.linked.ids, action.linked.total)
        AddAccount ->
          addAccount(
            canBankSync = viewModel.canBankSync,
            showSheet = { showAddAccount = true },
            createLocal = { createAccount() },
          )
        is OpenBankSyncSettings -> bankSyncSettings(action.id)
        is LinkBankAccount -> linkBankAccount(action.id)
        ReviewUncategorised -> transactions.uncategorised()
        is OpenSchedule -> editSchedule(action.id)
        OpenSchedules -> schedules()
        is OpenTransaction -> editTransaction(action.id)
        OpenTransactions -> transactions()
        Retry -> viewModel.retry()
        is OpenReport -> report(action.id)
        is PinReport -> viewModel.pinReport(action.id)
        is UnpinReport -> viewModel.unpinReport(action.id)
        is ReplaceReport -> viewModel.replaceReport(action.old, action.new)
        is SwapCards -> viewModel.swap(action.card, action.other)
        is ReorderCards -> viewModel.reorder(action.cards)
      }
    },
    modifier = modifier,
  )

  if (showAddAccount) {
    AddAccountSheet(
      onCreateLocal = { createAccount() },
      onBankSync = { bankSync() },
      onDismiss = { showAddAccount = false },
    )
  }
}

@Composable
private fun HomeScaffold(
  state: HomeState,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
  initialEditing: Boolean = false,
) {
  var isEditing by rememberSaveable { mutableStateOf(initialEditing) }
  val scrollState = rememberScrollState()
  val scrollArea = remember(scrollState) { AutoScrollArea(scrollState) }

  HomeContent(
    state = state,
    isEditing = isEditing,
    scrollArea = scrollArea,
    onToggleEditing = { isEditing = !isEditing },
    modifier = modifier,
  ) {
    if (state.isEmpty) {
      OnboardingCard(onAction = onAction)
    } else {
      CardGrid(state = state, isEditing = isEditing, scrollArea = scrollArea, onAction = onAction)
    }
  }
}

@Composable
private fun HomeCardFor(
  card: HomeCardType,
  state: HomeState,
  isEditing: Boolean,
  onAction: OnAction<HomeAction>,
) =
  when (card) {
    ThisMonth -> ThisMonthCard(state = state.thisMonth, onAction = onAction)

    Attention -> AttentionCard(state = state.attention, onAction = onAction)

    BankSync ->
      if (isEditing && state.bankSync == Empty) {
        HiddenCard(message = Strings.homeBankSyncHidden)
      } else {
        BankSyncCard(state = state.bankSync, onAction = onAction)
      }

    Upcoming ->
      if (isEditing && state.upcoming.isHidden) {
        HiddenCard(message = Strings.homeUpcomingHidden)
      } else {
        UpcomingCard(state = state.upcoming, onAction = onAction)
      }

    Recent ->
      if (isEditing && state.recent.isHidden) {
        HiddenCard(message = Strings.homeRecentHidden)
      } else {
        RecentCard(state = state.recent, onAction = onAction)
      }

    Accounts -> AccountsCard(state = state.accounts, onAction = onAction)

    Reports ->
      ReportsCard(state = state.reports, choices = state.reportChoices, onAction = onAction)
  }

@Composable
private fun HomeContent(
  state: HomeState,
  isEditing: Boolean,
  scrollArea: AutoScrollArea,
  onToggleEditing: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = scrollArea.scrollState

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavDrawerOrBackIconButton() },
        title = { HomeTitle(budgetName = state.budgetName) },
        actions = {
          if (!state.isEmpty) {
            AktualIconButton(
              imageVector = if (isEditing) AktualIcons.Check else AktualIcons.Pencil1,
              contentDescription = if (isEditing) Strings.homeReorderDone else Strings.homeReorder,
              onClick = onToggleEditing,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    val density = LocalDensity.current
    val topInset = with(density) { innerPadding.calculateTopPadding().toPx() }
    val bottomInset = with(density) { innerPadding.calculateBottomPadding().toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      Column(
        modifier =
          Modifier.fillMaxSize()
            .hazedTopBarContent(hazeState, innerPadding)
            .onGloballyPositioned { scrollArea.place(it, topInset, bottomInset) }
            .verticalScrollWithBar(scrollState, hazedTopBarContentPadding(hazeState, innerPadding))
            .padding(hazedTopBarContentPadding(hazeState, innerPadding))
            .padding(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
      ) {
        content()
        BottomSpacing()
      }
    }
  }
}

// Two columns once there's room for both, capped so the cards don't stretch across a wide monitor.
// Wide layouts leave out the accounts card, since the sidebar lists them
@Composable
private fun CardGrid(
  state: HomeState,
  isEditing: Boolean,
  scrollArea: AutoScrollArea,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.widthIn(max = CardGridMaxWidth)) {
    val columns = if (maxWidth < TwoColumnMinWidth) 1 else 2
    val cards =
      remember(state.cards, columns) {
        if (columns == 1) state.cards else state.cards.filter { it != Accounts }.toImmutableList()
      }
    ReorderableCards(
      cards = cards,
      columns = columns,
      isEditing = isEditing,
      scrollArea = scrollArea,
      onAction = onAction,
    ) { card ->
      HomeCardFor(card = card, state = state, isEditing = isEditing, onAction = onAction)
    }
  }
}

// These cards draw nothing when empty
private val UpcomingCardState.isHidden: Boolean
  get() = this == Empty

private val RecentCardState.isHidden: Boolean
  get() = this == Empty

private val TwoColumnMinWidth = 640.dp
private val CardGridMaxWidth = 1200.dp

@Composable
private fun HomeTitle(budgetName: String?, modifier: Modifier = Modifier) {
  Column(modifier = modifier) {
    Text(text = Strings.homeTitle, maxLines = 1, overflow = Ellipsis)
    if (budgetName != null) {
      Text(
        text = budgetName,
        style = MaterialTheme.typography.bodySmall,
        color = colors.textTertiary,
        maxLines = 1,
        overflow = Ellipsis,
      )
    }
  }
}

private const val PREVIEW_BUDGET_NAME = "Household budget"

private val PREVIEW_HOME =
  HomeState(
    budgetName = PREVIEW_BUDGET_NAME,
    thisMonth = PREVIEW_THIS_MONTH,
    attention = PREVIEW_ATTENTION,
    upcoming = PREVIEW_UPCOMING,
    recent = PREVIEW_RECENT,
    accounts = AccountsCardState.Loaded(PREVIEW_ACCOUNTS),
    reports = PREVIEW_REPORTS,
    bankSync = PREVIEW_BANK_SYNC,
    reportChoices = PREVIEW_REPORT_CHOICES,
  )

private class HomeStateProvider :
  ColorParamsProvider<HomeState>(
    "Loaded" to PREVIEW_HOME,
    "Loading" to HomeState(budgetName = PREVIEW_BUDGET_NAME),
    "Empty" to
      HomeState(
        budgetName = null,
        thisMonth = PREVIEW_THIS_MONTH,
        attention = Empty,
        upcoming = Empty,
        recent = Empty,
        accounts = Empty,
        reports = Empty,
        bankSync = Empty,
      ),
    "Failed" to
      HomeState(
        budgetName = PREVIEW_BUDGET_NAME,
        thisMonth = Failed,
        attention = Failed,
        upcoming = Failed,
        recent = Failed,
        accounts = Failed,
        reports = Failed,
        bankSync = Failed,
      ),
  )

private class WideHomeStateProvider : ColorParamsProvider<HomeState>(PREVIEW_HOME)

private class PrivateHomeStateProvider : ColorParamsProvider<HomeState>(PREVIEW_HOME)

@PortraitPreview
@Composable
private fun PreviewHomeScaffold(
  @PreviewParameter(HomeStateProvider::class) params: ColorParams<HomeState>,
) =
  PreviewWithColorParams(params) {
    HomeScaffold(state = this, onAction = {})
  }

@TabletPreview
@Composable
private fun PreviewTabletHomeScaffold(
  @PreviewParameter(HomeStateProvider::class) params: ColorParams<HomeState>,
) =
  PreviewWithColorParams(params) {
    HomeScaffold(state = this, onAction = {})
  }

@DesktopPreview
@Composable
private fun PreviewDesktopHomeScaffold(
  @PreviewParameter(WideHomeStateProvider::class) params: ColorParams<HomeState>,
) =
  PreviewWithColorParams(params) {
    HomeScaffold(state = this, onAction = {})
  }

@PortraitPreview
@Composable
private fun PreviewEditingHomeScaffold(
  @PreviewParameter(WideHomeStateProvider::class) params: ColorParams<HomeState>,
) =
  PreviewWithColorParams(params) {
    HomeScaffold(state = this, onAction = {}, initialEditing = true)
  }

@DesktopPreview
@Composable
private fun PreviewEditingDesktopHomeScaffold(
  @PreviewParameter(WideHomeStateProvider::class) params: ColorParams<HomeState>,
) =
  PreviewWithColorParams(params) {
    HomeScaffold(state = this, onAction = {}, initialEditing = true)
  }

@PortraitPreview
@Composable
private fun PreviewPrivateHomeScaffold(
  @PreviewParameter(PrivateHomeStateProvider::class) params: ColorParams<HomeState>,
) =
  PreviewWithColorParams(params, isPrivacyEnabled = true) {
    HomeScaffold(state = this, onAction = {})
  }

package aktual.budget.banksync.ui

import aktual.budget.banksync.vm.link.BankLogin
import aktual.budget.banksync.vm.link.BankLoginStatus
import aktual.budget.banksync.vm.link.ExternalAccountItem
import aktual.budget.banksync.vm.link.ExternalAccounts
import aktual.budget.banksync.vm.link.LinkBankAccountState
import aktual.budget.banksync.vm.link.LinkBankAccountViewModel
import aktual.budget.banksync.vm.link.LinkTarget
import aktual.budget.banksync.vm.link.LoginAccountType
import aktual.budget.banksync.vm.link.LoginBankItem
import aktual.budget.banksync.vm.link.LoginBanks
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSyncSource
import aktual.budget.model.Amount
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronLeft
import aktual.core.icons.CloudWarning
import aktual.core.icons.Key
import aktual.core.icons.Library
import aktual.core.icons.Refresh
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.BankSyncProvidersNavigator
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureCard
import aktual.core.ui.FailureScreen
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.formattedText
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.tableRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun LinkBankAccountScreen(
  id: AccountId?,
  back: BackNavigator,
  providers: BankSyncProvidersNavigator,
  modifier: Modifier = Modifier,
  viewModel: LinkBankAccountViewModel = linkBankAccountViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbars = LocalSnackbars.current
  val uriHandler = LocalUriHandler.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        Linked -> back()
        is LinkFailed -> snackbars.show { showLinkFailed(event.cause) }
        is OpenBrowser -> uriHandler.openUri(event.url)
      }
    }
  }

  // check again on return from setting one up
  LifecycleResumeEffect(viewModel) {
    viewModel.refreshProviders()
    onPauseOrDispose {}
  }

  LinkBankAccountScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        CloseLink -> back()
        RetryListing -> viewModel.reload()
        is SelectProvider -> viewModel.select(action.source)
        is LinkTo -> viewModel.link(action.accountId)
        is SetOffBudget -> viewModel.setOffBudget(action.offBudget)
        is SelectCountry -> viewModel.selectCountry(action.country)
        is SelectAccountType -> viewModel.selectAccountType(action.type)
        is LogIn -> viewModel.logIn(action.bankId)
        ReopenLogin -> viewModel.reopenLogin()
        CancelLogin -> viewModel.cancelLogin()
        OpenProviders -> providers()
      }
    },
  )
}

@Composable
private fun linkBankAccountViewModel(id: AccountId?) =
  assistedMetroViewModel<LinkBankAccountViewModel, LinkBankAccountViewModel.Factory>(
    key = id?.value ?: NEW_ACCOUNT_KEY,
  ) {
    create(id)
  }

@Composable
internal fun LinkBankAccountScaffold(
  state: LinkBankAccountState,
  onAction: OnAction<LinkBankAccountAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()
  var bankQuery by rememberSaveable { mutableStateOf("") }

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = { onAction(CloseLink) }) },
        title = {
          val isNew = state is Choosing && state.target is New
          Text(text = if (isNew) Strings.bankSyncLinkNewTitle else Strings.bankSyncLinkTitle)
        },
        actions = {
          if (state is Choosing && state.isLinking) {
            SyncingIndicator()
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      when (state) {
        Loading -> ShimmerLinkBankAccount(modifier = Modifier.padding(innerPadding))
        is Failure -> {
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.bankSyncLinkFailureTitle,
            reason = state.cause ?: Strings.bankSyncSettingsFailureMissing,
            action = backAction(onAction),
          )
        }
        is NoProviders -> {
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.bankSyncLinkNoProvidersTitle,
            reason = Strings.bankSyncLinkNoProvidersMessage,
            icon = AktualIcons.Library,
            tone = Neutral,
            action =
              if (state.hasServer) {
                FailureAction(
                  text = { Strings.bankSyncProvidersOpen },
                  icon = AktualIcons.Key,
                  onClick = { onAction(OpenProviders) },
                )
              } else {
                backAction(onAction)
              },
          )
        }
        is Choosing -> {
          LimitedWidthBox(
            modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
            contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
          ) { padding ->
            LazyColumn(
              modifier =
                Modifier.scrollbar(listState, hazedTopBarContentPadding(hazeState, innerPadding))
                  .padding(horizontal = Dimens.ScreenPadding),
              state = listState,
              contentPadding = padding,
              verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
            ) {
              choosing(state, bankQuery, { bankQuery = it }, onAction)
            }
          }
        }
      }
    }
  }
}

// Stands in for the header and the account list while the providers load
/** Keep in sync with [choosing] */
@Composable
private fun ShimmerLinkBankAccount(modifier: Modifier = Modifier) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .limitContentWidth(ListMaxWidth)
        .padding(horizontal = Dimens.ScreenPadding),
    verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().padding(BankSyncDS.headerPadding).shimmer(rememberShimmer(Window)),
      verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsItemSpacing),
    ) {
      ShimmerLine(typography.bodyMedium, Modifier.fillMaxWidth(fraction = 0.7f))
      ShimmerBlock(Modifier.fillMaxWidth().height(BankSyncDS.shimmerToggleHeight))
    }

    repeat(BankSyncDS.SHIMMER_ACCOUNT_ITEMS) { ShimmerBankSyncAccountItem() }
  }
}

private const val NEW_ACCOUNT_KEY = "new"

// Whether the new account goes off budget
private val BudgetOptions = persistentListOf(false, true)

private fun backAction(onAction: OnAction<LinkBankAccountAction>) =
  FailureAction(
    text = { Strings.navBack },
    icon = AktualIcons.CheveronLeft,
    onClick = { onAction(CloseLink) },
  )

// Keep in sync with [ShimmerLinkBankAccount]
private fun LazyListScope.choosing(
  state: LinkBankAccountState.Choosing,
  bankQuery: String,
  onBankQuery: (String) -> Unit,
  onAction: OnAction<LinkBankAccountAction>,
) {
  item(key = "header") {
    Column(
      modifier = Modifier.fillMaxWidth().padding(BankSyncDS.headerPadding),
      verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsItemSpacing),
    ) {
      when (val target = state.target) {
        is Existing -> {
          Text(
            text = Strings.bankSyncLinkChoose(target.name ?: Strings.bankSyncUnnamedAccount),
            style = typography.bodyMedium,
          )
        }
        is New -> {
          Text(
            text = Strings.bankSyncLinkNewChoose,
            style = typography.bodyMedium,
          )
          AktualSlidingToggleButton(
            modifier = Modifier.fillMaxWidth(),
            selected = target.offBudget,
            options = BudgetOptions,
            onSelect = { onAction(SetOffBudget(it)) },
            string = {
              if (it) Strings.commonOffBudget else Strings.commonOnBudget
            },
            isEnabled = !state.isLinking,
          )
        }
      }

      if (state.providers.size > 1) {
        AktualSlidingToggleButton(
          modifier = Modifier.fillMaxWidth(),
          selected = state.selected,
          options = state.providers,
          onSelect = { source -> onAction(SelectProvider(source)) },
          string = { source -> providerName(source) },
          isEnabled = !state.isLinking,
        )
      } else {
        Text(
          text = providerName(state.selected),
          style = typography.titleSmall,
          color = colors.textSecondary,
        )
      }
    }
  }

  when (val accounts = state.accounts) {
    Loading -> {
      items(count = BankSyncDS.SHIMMER_ACCOUNT_ITEMS, key = { "shimmer-$it" }) {
        ShimmerBankSyncAccountItem()
      }
    }
    is Failure -> {
      item(key = "failure") {
        ListingFailure(
          title = Strings.bankSyncLinkListFailed,
          cause = accounts.cause,
          onAction = onAction,
        )
      }
    }
    is NeedsLogin -> bankLogin(state.selected, accounts.login, bankQuery, onBankQuery, onAction)
    is Loaded -> {
      if (accounts.items.isEmpty()) {
        item(key = "empty") {
          Text(
            modifier = Modifier.padding(BankSyncDS.headerPadding),
            text = Strings.bankSyncLinkEmpty,
            style = typography.bodyMedium,
            color = colors.textTertiary,
          )
        }
      }
      items(accounts.items, key = { it.accountId }) { item ->
        ExternalAccountRow(
          item = item,
          enabled = !state.isLinking && item.linkedTo == null,
          onClick = { onAction(LinkTo(item.accountId)) },
        )
      }
    }
  }

  item(key = "bottom") { BottomSpacing() }
}

@Composable
internal fun ListingFailure(
  title: String,
  cause: String?,
  onAction: OnAction<LinkBankAccountAction>,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Center,
  ) {
    FailureCard(
      title = title,
      reason = cause ?: Strings.commonUnexpectedError,
      icon = AktualIcons.CloudWarning,
      action =
        FailureAction(
          text = { Strings.commonRetry },
          icon = AktualIcons.Refresh,
          onClick = { onAction(RetryListing) },
        ),
    )
  }
}

@Composable
private fun ExternalAccountRow(
  item: ExternalAccountItem,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .tableRow(colors)
        .clickable(enabled = enabled, onClick = onClick)
        .padding(BankSyncDS.itemCardPadding),
    horizontalArrangement = Arrangement.spacedBy(BankSyncDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(BankSyncDS.itemContentSpacing),
    ) {
      Text(
        text = item.name,
        style = typography.bodyMedium,
        fontWeight = SemiBold,
        color = if (item.linkedTo == null) colors.tableText else colors.textTertiary,
        maxLines = 1,
        overflow = Ellipsis,
      )

      item.institution?.let { institution ->
        Text(
          text = institution,
          style = typography.bodySmall,
          color = colors.textTertiary,
          maxLines = 1,
          overflow = Ellipsis,
        )
      }

      item.linkedTo?.let { linkedTo ->
        Text(
          text = Strings.bankSyncLinkLinkedTo(linkedTo),
          style = typography.bodySmall,
          color = colors.textTertiary,
          maxLines = 1,
          overflow = Ellipsis,
        )
      }
    }

    item.balance?.let { balance ->
      Text(
        text = balance.formattedText(),
        style = typography.bodyMedium,
        color = if (balance.isPositive()) colors.tableText else colors.numberNegative,
        maxLines = 1,
      )
    }
  }
}

@PortraitPreview
@Composable
private fun PreviewLinkBankAccountScaffold(
  @PreviewParameter(LinkBankAccountStateProvider::class) params: ColorParams<LinkBankAccountState>,
) = PreviewWithColorParams(params) { LinkBankAccountScaffold(state = this, onAction = {}) }

private val PreviewAccounts =
  persistentListOf(
    ExternalAccountItem("ACT-1", "Checking", "Bankity Bank", Amount(1234.56)),
    ExternalAccountItem("ACT-2", "Credit Card", "Bankity Bank", Amount(-56.78)),
    ExternalAccountItem("ACT-3", "Savings", "Other Bank", Amount(500), linkedTo = "Savings"),
  )

private val PreviewBanks =
  LoginBanks.Loaded(
    persistentListOf(
      LoginBankItem("MONZO_MONZGB2L", "Monzo"),
      LoginBankItem("REVOLUT_REVOGB21", "Revolut", isBeta = true),
      LoginBankItem("STARLING_SRLGGB3L", "Starling"),
    ),
  )

internal fun previewLogin(
  banks: LoginBanks = PreviewBanks,
  status: BankLoginStatus = Idle,
  accountType: LoginAccountType? = null,
  target: LinkTarget = LinkTarget.Existing("Cash"),
) =
  previewChoosing(
    accounts =
      ExternalAccounts.NeedsLogin(
        BankLogin(persistentListOf("GB", "IE"), country = "GB", banks, status, accountType),
      ),
    selected = if (accountType == null) GoCardless else EnableBanking,
    target = target,
  )

private fun previewChoosing(
  accounts: ExternalAccounts,
  isLinking: Boolean = false,
  selected: AccountSyncSource = SimpleFin,
  target: LinkTarget = LinkTarget.Existing("Cash"),
) =
  LinkBankAccountState.Choosing(
    target = target,
    providers = persistentListOf(GoCardless, EnableBanking, SimpleFin),
    selected = selected,
    accounts = accounts,
    isLinking = isLinking,
  )

private class LinkBankAccountStateProvider :
  ColorParamsProvider<LinkBankAccountState>(
    "Choosing" to previewChoosing(ExternalAccounts.Loaded(PreviewAccounts)),
    "Linking" to previewChoosing(ExternalAccounts.Loaded(PreviewAccounts), isLinking = true),
    "New account" to
      previewChoosing(ExternalAccounts.Loaded(PreviewAccounts), target = LinkTarget.New()),
    "Accounts loading" to previewChoosing(Loading),
    "Accounts failure" to previewChoosing(ExternalAccounts.Failure("Invalid access token")),
    "Login" to previewLogin(),
    "Login business" to previewLogin(accountType = Business),
    "Banks loading" to previewLogin(banks = Loading),
    "Banks failure" to previewLogin(banks = LoginBanks.Failure("Invalid secret")),
    "Waiting" to
      previewLogin(status = BankLoginStatus.Waiting("Monzo", link = "https://example.com")),
    "Timed out" to previewLogin(status = BankLoginStatus.Failed(cause = null, isTimeout = true)),
    "No providers" to LinkBankAccountState.NoProviders(hasServer = true),
    "No server" to LinkBankAccountState.NoProviders(hasServer = false),
    "Loading" to Loading,
    "Failure" to LinkBankAccountState.Failure(cause = null),
  )

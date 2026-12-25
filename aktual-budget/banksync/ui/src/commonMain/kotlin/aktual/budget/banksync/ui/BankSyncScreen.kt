package aktual.budget.banksync.ui

import aktual.budget.banksync.components.showBankSyncSummary
import aktual.budget.banksync.vm.BankSyncState
import aktual.budget.banksync.vm.BankSyncViewModel
import aktual.budget.banksync.vm.Empty
import aktual.budget.banksync.vm.Failure
import aktual.budget.banksync.vm.Loading
import aktual.budget.banksync.vm.Success
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowsSynchronize
import aktual.core.icons.Key
import aktual.core.icons.Library
import aktual.core.icons.Refresh
import aktual.core.l10n.Strings
import aktual.core.nav.BankSyncProvidersNavigator
import aktual.core.nav.BankSyncSettingsNavigator
import aktual.core.nav.LinkBankAccountNavigator
import aktual.core.nav.TransactionsNavigator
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
import aktual.core.ui.HazedPullToRefreshBox
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.hazedTopBar
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel

@Composable
internal fun BankSyncScreen(
  settings: BankSyncSettingsNavigator,
  link: LinkBankAccountNavigator,
  providers: BankSyncProvidersNavigator,
  transactions: TransactionsNavigator,
  modifier: Modifier = Modifier,
  viewModel: BankSyncViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbars = LocalSnackbars.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        is Finished ->
          snackbars.show {
            showBankSyncSummary(
              event.summary,
              onViewAdded = { transactions.synced(it.ids, it.total) },
            )
          }
      }
    }
  }

  // refresh on return, so the relative "last bank sync" times don't go stale
  LifecycleResumeEffect(viewModel) {
    viewModel.reload(showLoading = false)
    onPauseOrDispose {}
  }

  BankSyncScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        Reload -> viewModel.reload()
        SyncAll -> viewModel.syncAll()
        AddAccount -> link.addAccount()
        OpenProviders -> providers()
        is SyncAccount -> viewModel.sync(action.id)
        is OpenSettings -> settings(action.id)
        is OpenLink -> link(action.id)
      }
    },
  )
}

@Composable
private fun BankSyncScaffold(
  state: BankSyncState,
  onAction: OnAction<BankSyncAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavDrawerOrBackIconButton() },
        title = { Text(text = Strings.bankSyncTitle) },
        actions = {
          val canLink = state is Success && state.canLink || state is Empty && state.canSync
          if (canLink) {
            AktualIconButton(
              imageVector = AktualIcons.Key,
              contentDescription = Strings.bankSyncProvidersOpen,
              onClick = { onAction(OpenProviders) },
            )
          }
          if (state is Success && state.canLink) {
            AktualIconButton(
              imageVector = AktualIcons.Add,
              contentDescription = Strings.bankSyncAddAccount,
              onClick = { onAction(AddAccount) },
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box {
      PageBackground()

      HazedPullToRefreshBox(
        modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
        contentAlignment = Center,
        onRefresh = { onAction(Reload) },
        isRefreshing = state is Loading,
        hazeState = hazeState,
        innerPadding = innerPadding,
      ) { padding ->
        BankSyncContent(
          state = state,
          contentPadding = padding,
          onAction = onAction,
          listState = listState,
        )
      }

      val success = state as? Success
      CornerFabs(
        end = {
          AktualFab(
            text = Strings.bankSyncSyncAll,
            icon = AktualIcons.ArrowsSynchronize,
            isVisible = success != null && success.canSync && success.providers.isNotEmpty(),
            isExpanded = listState.isScrollingUp(),
            isLoading = success?.isSyncing == true,
            onClick = { onAction(SyncAll) },
          )
        },
      )
    }
  }
}

@Composable
private fun BankSyncContent(
  state: BankSyncState,
  contentPadding: PaddingValues,
  onAction: OnAction<BankSyncAction>,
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
          repeat(times = 10) { ShimmerBankSyncAccountItem() }
          BottomSpacing()
        }
      }
      is Empty -> {
        FailureScreen(
          title = Strings.bankSyncEmpty,
          reason = Strings.bankSyncNotice,
          icon = AktualIcons.Library,
          tone = Neutral,
          action =
            FailureAction(
                text = { Strings.bankSyncAddAccount },
                icon = AktualIcons.Add,
                onClick = { onAction(AddAccount) },
              )
              .takeIf { state.canSync },
        )
      }
      is Failure -> {
        FailureScreen(
          title = Strings.bankSyncFailureTitle,
          reason = state.cause ?: Strings.commonUnexpectedError,
          action =
            FailureAction(
              text = { Strings.commonRetry },
              icon = AktualIcons.Refresh,
              onClick = { onAction(Reload) },
            ),
        )
      }
      is Success -> {
        ContentSuccess(
          state = state,
          listState = listState,
          contentPadding = contentPadding,
          onAction = onAction,
        )
      }
    }
  }
}

@Composable
private fun ContentSuccess(
  state: Success,
  listState: LazyListState,
  contentPadding: PaddingValues,
  onAction: OnAction<BankSyncAction>,
  modifier: Modifier = Modifier,
) {
  LimitedWidthBox(modifier = modifier, contentPadding = contentPadding) { padding ->
    LazyColumn(
      modifier = Modifier.scrollbar(listState, contentPadding),
      state = listState,
      contentPadding = padding,
      verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
    ) {
      item(key = "notice") {
        NoticeBanner(text = Strings.bankSyncNotice, icon = AktualIcons.Library)
      }

      for ([source, status, accounts] in state.providers) {
        item(key = "provider-${source.value}") {
          ProviderHeader(source = source, status = status)
        }
        items(accounts, key = { it.id.value }) { account ->
          BankSyncAccountItem(
            account = account,
            isLinked = true,
            onClick = { onAction(OpenSettings(account.id)) },
            sync =
              if (state.canSync && status != NeedsPassword) {
                AccountSync(
                  enabled = !state.isSyncing,
                  onClick = { onAction(SyncAccount(account.id)) },
                )
              } else {
                null
              },
          )
        }
      }

      if (state.unlinked.isNotEmpty()) {
        item(key = "unlinked") { UnlinkedHeader(canLink = state.canLink) }
        items(state.unlinked, key = { it.id.value }) { account ->
          BankSyncAccountItem(
            account = account,
            isLinked = false,
            onClick = { onAction(OpenLink(account.id)) }.takeIf { state.canLink },
          )
        }
      }

      item {
        // Room to scroll the last account out from under the sync button
        VerticalSpacer(FabClearance)
        BottomSpacing()
      }
    }
  }
}

@Preview
@Composable
private fun PreviewBankSyncScaffold(
  @PreviewParameter(BankSyncStateProvider::class) params: ColorParams<BankSyncState>,
) = PreviewWithColorParams(params) { BankSyncScaffold(state = this, onAction = {}) }

private class BankSyncStateProvider :
  ColorParamsProvider<BankSyncState>(
    "Success" to BankSyncPreview.success,
    "Syncing" to BankSyncPreview.syncing,
    "Unlinked only" to BankSyncPreview.unlinkedOnly,
    "Empty can sync" to Empty(canSync = true),
    "Empty" to Empty(),
    "Loading" to Loading,
    "Failure" to Failure("Some problem happened"),
  )

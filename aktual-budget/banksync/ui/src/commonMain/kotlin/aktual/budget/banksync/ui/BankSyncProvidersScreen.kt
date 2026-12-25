package aktual.budget.banksync.ui

import aktual.budget.banksync.vm.providers.BankSyncProviderItem
import aktual.budget.banksync.vm.providers.BankSyncProvidersState
import aktual.budget.banksync.vm.providers.BankSyncProvidersViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronLeft
import aktual.core.icons.Key
import aktual.core.icons.Servers
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.BankSyncProviderSetupNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun BankSyncProvidersScreen(
  back: BackNavigator,
  setUp: BankSyncProviderSetupNavigator,
  modifier: Modifier = Modifier,
  viewModel: BankSyncProvidersViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbars = LocalSnackbars.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        Reset -> snackbars.show { showProviderReset() }
        is ResetFailed -> snackbars.show { showProviderResetFailed(event.error) }
      }
    }
  }

  // check again on return, since one might have just been set up
  LifecycleResumeEffect(viewModel) {
    viewModel.refresh()
    onPauseOrDispose {}
  }

  BankSyncProvidersScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        CloseProviders -> back()
        is SetUpProvider -> setUp(action.source)
        is ResetProvider -> viewModel.reset(action.source)
      }
    },
  )
}

@Composable
internal fun BankSyncProvidersScaffold(
  state: BankSyncProvidersState,
  onAction: OnAction<BankSyncProvidersAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = { onAction(CloseProviders) }) },
        title = { Text(text = Strings.bankSyncProvidersTitle) },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      when (state) {
        NoServer -> {
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.bankSyncProvidersTitle,
            reason = Strings.bankSyncProvidersNoServer,
            icon = AktualIcons.Servers,
            tone = Neutral,
            action =
              FailureAction(
                text = { Strings.navBack },
                icon = AktualIcons.CheveronLeft,
                onClick = { onAction(CloseProviders) },
              ),
          )
        }
        ApiKeySession -> {
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.bankSyncProvidersTitle,
            reason = Strings.bankSyncProvidersApiKey,
            icon = AktualIcons.Key,
            tone = Neutral,
            action =
              FailureAction(
                text = { Strings.navBack },
                icon = AktualIcons.CheveronLeft,
                onClick = { onAction(CloseProviders) },
              ),
          )
        }
        is Loaded -> {
          BankSyncProvidersContent(
            modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
            state = state,
            scrollState = scrollState,
            contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
            onAction = onAction,
          )
        }
      }
    }
  }
}

@Composable
private fun BankSyncProvidersContent(
  state: BankSyncProvidersState.Loaded,
  scrollState: ScrollState,
  contentPadding: PaddingValues,
  onAction: OnAction<BankSyncProvidersAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScrollWithBar(scrollState, contentPadding)
        .padding(contentPadding)
        .limitContentWidth()
        .padding(Dimens.ScreenPadding),
    verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsFieldSpacing),
  ) {
    Text(
      text = Strings.bankSyncProvidersMessage,
      style = typography.bodyMedium,
      color = colors.textTertiary,
    )

    for (item in state.providers) {
      ProviderItem(
        item = item,
        isResetting = state.resetting == item.source,
        canReset = state.resetting == null,
        onAction = onAction,
      )
    }

    BottomSpacing()
  }
}

@Composable
private fun ProviderItem(
  item: BankSyncProviderItem,
  isResetting: Boolean,
  canReset: Boolean,
  onAction: OnAction<BankSyncProvidersAction>,
  modifier: Modifier = Modifier,
) {
  var showConfirm by remember { mutableStateOf(false) }
  val name = providerName(item.source)

  CardRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = BankSyncDS.itemCardPadding,
    horizontalArrangement = Arrangement.spacedBy(BankSyncDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsLabelSpacing),
    ) {
      Text(text = name, style = typography.bodyLarge, color = colors.tableText)
      ProviderStatusChip(item.status)
    }

    when (item.status) {
      Configured -> {
        if (isResetting) {
          SyncingIndicator()
        } else {
          AktualButton(
            text = Strings.bankSyncProvidersReset,
            isEnabled = canReset,
            onClick = { showConfirm = true },
          )
        }
      }
      NotConfigured,
      Failed -> {
        AktualButton(
          text = Strings.bankSyncProvidersSetUp,
          onClick = { onAction(SetUpProvider(item.source)) },
        )
      }
      Checking,
      NoServer,
      NeedsPassword -> {
        // nothing to do until it's known whether it's set up
      }
    }
  }

  if (showConfirm) {
    ResetDialog(
      name = name,
      onDismiss = { showConfirm = false },
      onConfirm = {
        showConfirm = false
        onAction(ResetProvider(item.source))
      },
    )
  }
}

@Composable
private fun ResetDialog(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
  AktualAlertDialog(
    title = Strings.bankSyncProvidersResetTitle(name),
    onDismissRequest = onDismiss,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      DialogTextButton(
        kind = Destructive,
        text = Strings.bankSyncProvidersResetConfirm,
        onClick = onConfirm,
      )
    },
  ) {
    Text(Strings.bankSyncProvidersResetMessage)
  }
}

@PortraitPreview
@Composable
private fun PreviewBankSyncProvidersScaffold(
  @PreviewParameter(BankSyncProvidersStateProvider::class)
  params: ColorParams<BankSyncProvidersState>,
) = PreviewWithColorParams(params) { BankSyncProvidersScaffold(state = this, onAction = {}) }

internal val PreviewLoaded =
  BankSyncProvidersState.Loaded(
    providers =
      persistentListOf(
        BankSyncProviderItem(GoCardless, Configured),
        BankSyncProviderItem(EnableBanking, NotConfigured),
        BankSyncProviderItem(SimpleFin, Failed),
        BankSyncProviderItem(PluggyAi, Checking),
        BankSyncProviderItem(Akahu, NotConfigured),
      ),
  )

private class BankSyncProvidersStateProvider :
  ColorParamsProvider<BankSyncProvidersState>(
    "Loaded" to PreviewLoaded,
    "Resetting" to PreviewLoaded.copy(resetting = GoCardless),
    "No server" to NoServer,
    "API key session" to ApiKeySession,
  )

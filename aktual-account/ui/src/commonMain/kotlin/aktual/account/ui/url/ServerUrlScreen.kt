package aktual.account.ui.url

import aktual.account.ui.login.MaxContentWidth
import aktual.account.ui.password.AnimatedBanner
import aktual.account.ui.password.SpacedBanner
import aktual.account.vm.ServerUrlError
import aktual.account.vm.ServerUrlViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.Cog
import aktual.core.icons.InformationOutline
import aktual.core.l10n.Strings
import aktual.core.model.AktualVersions
import aktual.core.model.Protocol
import aktual.core.nav.BootstrapNavigator
import aktual.core.nav.BudgetNavRailNavigator
import aktual.core.nav.InfoNavigator
import aktual.core.nav.LoginNavigator
import aktual.core.nav.SettingsNavigator
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.ErrorBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VersionsText
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.limitContentWidth
import aktual.core.ui.overlappingImePadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.rememberLocalNetworkPermissionRequest
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel

@Composable
fun ServerUrlScreen(
  toLogin: LoginNavigator,
  toBootstrap: BootstrapNavigator,
  toInfo: InfoNavigator,
  toBudget: BudgetNavRailNavigator,
  toSettings: SettingsNavigator,
  viewModel: ServerUrlViewModel = metroViewModel(),
) {
  val versions by viewModel.versions.collectAsStateWithLifecycle()
  val enteredUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
  val protocol by viewModel.protocol.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val isEnabled by viewModel.isEnabled.collectAsStateWithLifecycle()
  val error by viewModel.error.collectAsStateWithLifecycle()
  val certificatePrompt by viewModel.certificatePrompt.collectAsStateWithLifecycle()

  val requestLocalNetworkPermission =
    rememberLocalNetworkPermissionRequest(
      openSettingsIfBlocked = true,
      onResult = viewModel::onLocalNetworkPermissionResult,
    )

  LaunchedEffect(Unit) {
    while (true) {
      viewModel.localNetworkPermissionRequests.receive()
      requestLocalNetworkPermission()
    }
  }

  DisposableEffect(Unit) { onDispose { viewModel.clearState() } }

  LaunchedEffect(Unit) {
    // Don't consumeEach here, it'll cancel the channel when we nav forward
    for (destination in viewModel.navDestination) {
      when (destination) {
        ToBootstrap -> toBootstrap()
        ToLogin -> toLogin()
        ToAbout -> toInfo()
        ToDemo -> toBudget()
      }
    }
  }

  val onAction: OnAction<ServerUrlAction> = { action ->
    when (action) {
      ConfirmUrl -> viewModel.onClickConfirm()
      OpenAbout -> viewModel.onClickAbout()
      OpenSettings -> toSettings()
      is EnterUrl -> viewModel.onEnterUrl(action.url)
      is SelectProtocol -> viewModel.onSelectProtocol(action.protocol)
      TryDemo -> viewModel.onClickTryDemo()
      TrustCertificate -> viewModel.onClickTrustCertificate()
      DismissCertificate -> viewModel.onDismissCertificate()
      ViewCertificate -> viewModel.onClickViewCertificate()
    }
  }

  ServerUrlScaffold(
    url = enteredUrl,
    protocol = protocol,
    versions = versions,
    isEnabled = isEnabled,
    isLoading = isLoading,
    errorMessage = error?.message(),
    isErrorClickable = error is UntrustedCertificate,
    onAction = onAction,
  )

  certificatePrompt?.let { prompt -> CertificateSheet(prompt, onAction) }
}

@Composable
private fun ServerUrlError.message(): String =
  when (this) {
    is Failed -> message
    LocalNetworkBlocked -> Strings.serverUrlLocalNetworkBlocked
    is UntrustedCertificate -> Strings.serverUrlNotTrusted(hostAndPort.toString())
  }

@Composable
internal fun ServerUrlScaffold(
  url: String,
  protocol: Protocol,
  versions: AktualVersions,
  isEnabled: Boolean,
  isLoading: Boolean,
  errorMessage: String?,
  isErrorClickable: Boolean,
  onAction: OnAction<ServerUrlAction>,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        title = {},
        actions = {
          AktualIconButton(
            kind = Normal,
            modifier = Modifier.padding(horizontal = Dimens.Medium),
            onClick = { onAction(OpenAbout) },
            imageVector = AktualIcons.InformationOutline,
            contentDescription = Strings.commonAbout,
          )

          AktualIconButton(
            kind = Normal,
            modifier = Modifier.padding(end = Dimens.Medium),
            onClick = { onAction(OpenSettings) },
            imageVector = AktualIcons.Cog,
            contentDescription = Strings.commonSettings,
          )
        },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      ServerUrlContent(
        modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
        scrollState = scrollState,
        contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
        url = url,
        protocol = protocol,
        versions = versions,
        isEnabled = isEnabled,
        isLoading = isLoading,
        errorMessage = errorMessage,
        isErrorClickable = isErrorClickable,
        onAction = onAction,
      )
    }
  }
}

@Stable
@Composable
private fun ServerUrlContent(
  url: String,
  protocol: Protocol,
  versions: AktualVersions,
  isEnabled: Boolean,
  isLoading: Boolean,
  errorMessage: String?,
  isErrorClickable: Boolean,
  scrollState: ScrollState,
  contentPadding: PaddingValues,
  onAction: OnAction<ServerUrlAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .overlappingImePadding()
          .verticalScrollWithBar(scrollState, contentPadding, behindBottomBars = false)
          .padding(contentPadding)
          .limitContentWidth(MaxContentWidth)
          .padding(horizontal = Dimens.Huge),
    ) {
      Text(text = Strings.serverUrlTitle, style = typography.headlineLarge)

      VerticalSpacer(Dimens.Large)

      Text(
        text = Strings.serverUrlMessage,
        color = colors.pageTextLight,
        style = typography.bodyLarge,
      )

      VerticalSpacer(Dimens.Huge)

      InputFields(
        modifier = Modifier.fillMaxWidth(),
        url = url,
        protocol = protocol,
        onAction = onAction,
      )

      VerticalSpacer(Dimens.Huge)

      AktualButton(
        kind = Primary,
        modifier = Modifier.fillMaxWidth(),
        text = Strings.commonConfirm,
        isLoading = isLoading,
        isEnabled = isEnabled,
        onClick = { onAction(ConfirmUrl) },
      )

      VerticalSpacer(Dimens.Medium)

      AktualButton(
        kind = Primary,
        variant = Secondary,
        modifier = Modifier.fillMaxWidth(),
        text = Strings.serverUrlTryDemo,
        isEnabled = !isLoading,
        onClick = { onAction(TryDemo) },
      )

      AnimatedBanner(visible = errorMessage != null) {
        errorMessage?.let { message ->
          SpacedBanner {
            ErrorBanner(
              text = message,
              onClick = { onAction(ViewCertificate) }.takeIf { isErrorClickable },
            )
          }
        }
      }
    }

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.Huge)) {
      VersionsText(modifier = Modifier.align(BottomEnd), versions = versions)
    }

    BottomSpacing()
  }
}

@Composable
@PortraitPreview
private fun PreviewServerUrlScaffold(
  @PreviewParameter(ServerUrlScaffoldProvider::class) params: ColorParams<ServerUrlScaffoldParams>,
) =
  PreviewWithColorParams(params) {
    ServerUrlScaffold(
      url = url,
      protocol = protocol,
      versions = Dummy,
      isEnabled = true,
      isLoading = isLoading,
      onAction = {},
      errorMessage = errorMessage,
      isErrorClickable = false,
    )
  }

private data class ServerUrlScaffoldParams(
  val url: String,
  val protocol: Protocol,
  val isLoading: Boolean,
  val errorMessage: String?,
)

private class ServerUrlScaffoldProvider :
  ColorParamsProvider<ServerUrlScaffoldParams>(
    "Empty" to
      ServerUrlScaffoldParams(
        url = "",
        protocol = Https,
        isLoading = false,
        errorMessage = null,
      ),
    "Loading with error" to
      ServerUrlScaffoldParams(
        url = "my.server.com:1234/path",
        protocol = Http,
        isLoading = true,
        errorMessage =
          "Hello this is an error message, split over multiple lines so you can see how it behaves",
      ),
  )

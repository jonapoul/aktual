package aktual.account.ui.login

import aktual.account.ui.password.AnimatedBanner
import aktual.account.vm.LoginResult
import aktual.account.vm.LoginViewModel
import aktual.account.vm.OpenIdFirstLogin
import aktual.account.vm.ServerStatus
import aktual.core.icons.AktualIcons
import aktual.core.icons.Cog
import aktual.core.l10n.Strings
import aktual.core.model.AktualVersions
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.nav.BackNavigator
import aktual.core.nav.BootstrapNavigator
import aktual.core.nav.ListBudgetsNavigator
import aktual.core.nav.ServerUrlNavigator
import aktual.core.nav.SettingsNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualSnackbarHost
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.LandscapePreview
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VersionsText
import aktual.core.ui.WarningBanner
import aktual.core.ui.WavyBackground
import aktual.core.ui.bottomNavBarPadding
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.overlappingImePadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.showWarningSnackbar
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
fun LoginScreen(
  back: BackNavigator,
  toServerUrl: ServerUrlNavigator,
  toBootstrap: BootstrapNavigator,
  toListBudgets: ListBudgetsNavigator,
  toSettings: SettingsNavigator,
  sessionEnded: Boolean = false,
  viewModel: LoginViewModel = metroViewModel(),
) {
  val versions by viewModel.versions.collectAsStateWithLifecycle()
  val serverUrl by viewModel.serverUrl.collectAsStateWithLifecycle()
  val serverStatus by viewModel.serverStatus.collectAsStateWithLifecycle()
  val enteredPassword by viewModel.enteredPassword.collectAsStateWithLifecycle()
  val enteredApiKey by viewModel.enteredApiKey.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val loginFailure by viewModel.loginFailure.collectAsStateWithLifecycle()
  val loginMethods by viewModel.loginMethods.collectAsStateWithLifecycle()
  val selectedLoginMethod by viewModel.selectedLoginMethod.collectAsStateWithLifecycle()
  val openIdFirstLogin by viewModel.openIdFirstLogin.collectAsStateWithLifecycle()
  val openIdRedirectUrl by viewModel.openIdRedirectUrl.collectAsStateWithLifecycle()
  val needsBootstrap by viewModel.needsBootstrap.collectAsStateWithLifecycle()

  LaunchedEffect(viewModel.token) { viewModel.token.collect { toListBudgets() } }

  SideEffect(needsBootstrap) { if (needsBootstrap) toBootstrap() }

  val uriHandler = LocalUriHandler.current
  val snackbarHostState = remember { SnackbarHostState() }
  val timeoutMessage = Strings.loginTimeout
  LaunchedEffect(viewModel.events) {
    viewModel.events.collect { event ->
      when (event) {
        Timeout -> snackbarHostState.showWarningSnackbar(timeoutMessage)
        is Redirect -> uriHandler.openUri(event.url)
      }
    }
  }

  DisposableEffect(Unit) {
    onDispose(viewModel::clearState)
  }

  LoginScaffold(
    versions = versions,
    serverUrl = serverUrl,
    serverStatus = serverStatus,
    sessionEnded = sessionEnded,
    enteredPassword = enteredPassword,
    enteredApiKey = enteredApiKey,
    isLoading = isLoading,
    loginFailure = loginFailure,
    loginMethods = loginMethods,
    selectedLoginMethod = selectedLoginMethod,
    openIdFirstLogin = openIdFirstLogin,
    openIdRedirectUrl = openIdRedirectUrl,
    snackbarHostState = snackbarHostState,
    onAction = { action ->
      when (action) {
        ChangeServer -> toServerUrl()
        NavBack -> back()
        OpenSettings -> toSettings()
        SignIn -> viewModel.onClickSignIn()
        RetryConnection -> viewModel.retryConnection()
        RetryOpenIdCheck -> viewModel.retryOpenIdCheck()
        CancelOpenId -> viewModel.onCancelOpenId()
        is OpenUrl -> uriHandler.openUri(action.url)
        is EnterPassword -> viewModel.onEnterPassword(action.password)
        is EnterApiKey -> viewModel.onEnterApiKey(action.apiKey)
        is SelectLoginMethod -> viewModel.onSelectLoginMethod(action.method)
      }
    },
  )
}

@Composable
internal fun LoginScaffold(
  versions: AktualVersions,
  serverUrl: ServerUrl?,
  serverStatus: ServerStatus,
  enteredPassword: Password,
  enteredApiKey: Token,
  isLoading: Boolean,
  loginFailure: LoginResult.Failure?,
  loginMethods: ImmutableList<LoginMethod>,
  selectedLoginMethod: LoginMethod,
  onAction: OnAction<LoginAction>,
  sessionEnded: Boolean = false,
  openIdFirstLogin: OpenIdFirstLogin = NotFirst,
  openIdRedirectUrl: String? = null,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = {},
        actions = {
          AktualIconButton(
            kind = Normal,
            modifier = Modifier.padding(horizontal = Dimens.Medium),
            onClick = { onAction(OpenSettings) },
            imageVector = AktualIcons.Cog,
            contentDescription = Strings.commonSettings,
          )
        },
      )
    },
    snackbarHost = {
      AktualSnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(bottom = LocalBottomSpacing.current + bottomNavBarPadding()),
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      Content(
        modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
        scrollState = scrollState,
        contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
        versions = versions,
        serverUrl = serverUrl,
        serverStatus = serverStatus,
        sessionEnded = sessionEnded,
        enteredPassword = enteredPassword,
        enteredApiKey = enteredApiKey,
        isLoading = isLoading,
        loginFailure = loginFailure,
        loginMethods = loginMethods,
        selectedLoginMethod = selectedLoginMethod,
        openIdFirstLogin = openIdFirstLogin,
        openIdRedirectUrl = openIdRedirectUrl,
        onAction = onAction,
      )
    }
  }
}

@Composable
private fun Content(
  versions: AktualVersions,
  serverUrl: ServerUrl?,
  serverStatus: ServerStatus,
  enteredPassword: Password,
  enteredApiKey: Token,
  isLoading: Boolean,
  loginFailure: LoginResult.Failure?,
  loginMethods: ImmutableList<LoginMethod>,
  selectedLoginMethod: LoginMethod,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
  scrollState: ScrollState = rememberScrollState(),
  contentPadding: PaddingValues = PaddingValues(),
  sessionEnded: Boolean = false,
  openIdFirstLogin: OpenIdFirstLogin = NotFirst,
  openIdRedirectUrl: String? = null,
) {
  Column(modifier = modifier.fillMaxSize(), horizontalAlignment = CenterHorizontally) {
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .overlappingImePadding()
          .verticalScrollWithBar(scrollState, contentPadding, behindBottomBars = false)
          .wrapContentWidth(CenterHorizontally)
          .widthIn(max = MaxContentWidth)
          .padding(contentPadding)
          .padding(horizontal = Dimens.Huge, vertical = Dimens.Medium),
      verticalArrangement = Arrangement.spacedBy(Dimens.VeryHuge),
    ) {
      if (sessionEnded) {
        WarningBanner(modifier = Modifier.fillMaxWidth(), text = Strings.loginSessionEnded)
      }

      ServerCard(
        modifier = Modifier.fillMaxWidth(),
        serverUrl = serverUrl,
        status = serverStatus,
        onAction = onAction,
      )

      Column(verticalArrangement = Arrangement.spacedBy(Dimens.Large)) {
        Text(text = Strings.loginTitle, style = typography.headlineLarge)

        selectedLoginMethod.message()?.let { message ->
          Text(text = message, color = colors.pageTextLight, style = typography.bodyLarge)
        }
      }

      val isWrongPassword = loginFailure is InvalidPassword
      when (selectedLoginMethod) {
        LoginMethod.Password -> {
          PasswordLogin(
            modifier = Modifier.fillMaxWidth(),
            isLoading = isLoading,
            enteredPassword = enteredPassword,
            isWrongPassword = isWrongPassword,
            onAction = onAction,
          )
        }

        Header -> {
          HeaderLogin(
            modifier = Modifier.fillMaxWidth(),
            isLoading = isLoading,
            hasFailure = loginFailure != null,
            onAction = onAction,
          )
        }

        OpenId -> {
          OpenIdLogin(
            modifier = Modifier.fillMaxWidth(),
            isLoading = isLoading,
            firstLogin = openIdFirstLogin,
            enteredPassword = enteredPassword,
            isWrongPassword = isWrongPassword,
            redirectUrl = openIdRedirectUrl,
            onAction = onAction,
          )
        }

        ApiKey -> {
          ApiKeyLogin(
            modifier = Modifier.fillMaxWidth(),
            isLoading = isLoading,
            enteredApiKey = enteredApiKey,
            isInvalidKey = loginFailure is InvalidApiKey,
            onAction = onAction,
          )
        }

        Unknown -> {}
      }

      // Wrong passwords and keys show under their field instead
      val bannerFailure = loginFailure?.takeIf { it !is InvalidPassword && it !is InvalidApiKey }
      AnimatedBanner(visible = bannerFailure != null) {
        bannerFailure?.let { LoginFailureText(modifier = Modifier.fillMaxWidth(), result = it) }
      }

      val otherMethods =
        remember(loginMethods, selectedLoginMethod) {
          (loginMethods - selectedLoginMethod).toImmutableList()
        }
      if (otherMethods.isNotEmpty()) {
        OtherLoginMethods(
          modifier = Modifier.fillMaxWidth(),
          methods = otherMethods,
          onAction = onAction,
        )
      }
    }

    VersionsText(modifier = Modifier.align(Alignment.End), versions = versions)

    BottomSpacing()
  }
}

@Composable
private fun LoginMethod.message(): String? =
  when (this) {
    LoginMethod.Password -> Strings.loginMessagePassword
    Header -> Strings.loginMessageHeader
    OpenId -> Strings.loginOpenidMessage
    ApiKey -> Strings.loginMessageApiKey
    Unknown -> null
  }

internal val MaxContentWidth = 440.dp

@Composable
@PortraitPreview
@LandscapePreview
private fun PreviewLoginScaffold(
  @PreviewParameter(LoginScaffoldProvider::class) params: ColorParams<LoginScaffoldParams>,
) =
  PreviewWithColorParams(params) {
    LoginScaffold(
      versions = versions,
      serverUrl = ServerUrl(protocol = Https, baseUrl = "budget.example.com"),
      serverStatus = serverStatus,
      sessionEnded = sessionEnded,
      enteredPassword = password,
      enteredApiKey = apiKey,
      isLoading = isLoading,
      loginFailure = loginFailure,
      loginMethods = loginMethods,
      selectedLoginMethod = selectedLoginMethod,
      onAction = {},
    )
  }

private data class LoginScaffoldParams(
  val versions: AktualVersions = Dummy,
  val password: Password = Dummy,
  val apiKey: Token = Token(""),
  val isLoading: Boolean = false,
  val loginFailure: LoginResult.Failure? = null,
  val loginMethods: ImmutableList<LoginMethod> = persistentListOf(),
  val selectedLoginMethod: LoginMethod = LoginMethod.Password,
  val serverStatus: ServerStatus = Connected,
  val sessionEnded: Boolean = false,
)

private val ALL_METHODS = (LoginMethod.entries - LoginMethod.Unknown).toImmutableList()

private class LoginScaffoldProvider :
  ColorParamsProvider<LoginScaffoldParams>(
    "Empty" to LoginScaffoldParams(password = Empty, isLoading = false),
    "Session ended" to
      LoginScaffoldParams(password = Empty, sessionEnded = true, serverStatus = Unreachable),
    "Loading with failure" to
      LoginScaffoldParams(
        password = Dummy,
        isLoading = true,
        loginFailure = InvalidPassword,
      ),
    "Password" to
      LoginScaffoldParams(loginMethods = ALL_METHODS, selectedLoginMethod = LoginMethod.Password),
    "Header loading" to
      LoginScaffoldParams(
        loginMethods = ALL_METHODS,
        selectedLoginMethod = Header,
        isLoading = true,
      ),
    "OpenID" to LoginScaffoldParams(loginMethods = ALL_METHODS, selectedLoginMethod = OpenId),
    "API key" to LoginScaffoldParams(loginMethods = ALL_METHODS, selectedLoginMethod = ApiKey),
  )

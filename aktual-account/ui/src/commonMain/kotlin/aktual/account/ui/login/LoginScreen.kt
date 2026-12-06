package aktual.account.ui.login

import aktual.account.vm.LoginResult
import aktual.account.vm.LoginViewModel
import aktual.account.vm.OpenIdFirstLogin
import aktual.core.icons.AktualIcons
import aktual.core.icons.Cog
import aktual.core.l10n.Strings
import aktual.core.model.AktualVersions
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.Token
import aktual.core.nav.BackNavigator
import aktual.core.nav.ListBudgetsNavigator
import aktual.core.nav.ServerUrlNavigator
import aktual.core.nav.SettingsNavigator
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualSnackbar
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.LandscapePreview
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VersionsText
import aktual.core.ui.WavyBackground
import aktual.core.ui.bottomNavBarPadding
import aktual.core.ui.showWarningSnackbar
import aktual.core.ui.transparentTopAppBarColors
import alakazam.compose.VerticalSpacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
  toListBudgets: ListBudgetsNavigator,
  toSettings: SettingsNavigator,
  sessionEnded: Boolean = false,
  viewModel: LoginViewModel = metroViewModel(),
) {
  var showSessionEnded by rememberSaveable { mutableStateOf(sessionEnded) }
  if (showSessionEnded) {
    SessionEndedDialog(onDismiss = { showSessionEnded = false })
  }

  val versions by viewModel.versions.collectAsStateWithLifecycle()
  val enteredPassword by viewModel.enteredPassword.collectAsStateWithLifecycle()
  val enteredApiKey by viewModel.enteredApiKey.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val loginFailure by viewModel.loginFailure.collectAsStateWithLifecycle()
  val loginMethods by viewModel.loginMethods.collectAsStateWithLifecycle()
  val selectedLoginMethod by viewModel.selectedLoginMethod.collectAsStateWithLifecycle()
  val openIdFirstLogin by viewModel.openIdFirstLogin.collectAsStateWithLifecycle()

  LaunchedEffect(viewModel.token) { viewModel.token.collect { toListBudgets() } }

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
    enteredPassword = enteredPassword,
    enteredApiKey = enteredApiKey,
    isLoading = isLoading,
    loginFailure = loginFailure,
    loginMethods = loginMethods,
    selectedLoginMethod = selectedLoginMethod,
    openIdFirstLogin = openIdFirstLogin,
    snackbarHostState = snackbarHostState,
    onAction = { action ->
      when (action) {
        ChangeServer -> toServerUrl()
        NavBack -> back()
        OpenSettings -> toSettings()
        SignIn -> viewModel.onClickSignIn()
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
  enteredPassword: Password,
  enteredApiKey: Token,
  isLoading: Boolean,
  loginFailure: LoginResult.Failure?,
  loginMethods: ImmutableList<LoginMethod>,
  selectedLoginMethod: LoginMethod,
  onAction: OnAction<LoginAction>,
  openIdFirstLogin: OpenIdFirstLogin = NotFirst,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
  Scaffold(
    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      TopAppBar(
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = {},
        actions = {
          AktualIconButton(
            kind = Normal,
            modifier = Modifier.padding(horizontal = 5.dp),
            onClick = { onAction(OpenSettings) },
            imageVector = AktualIcons.Cog,
            contentDescription = Strings.commonSettings,
          )
        },
        scrollBehavior = scrollBehavior,
      )
    },
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(bottom = LocalBottomSpacing.current + bottomNavBarPadding()),
        snackbar = ::AktualSnackbar,
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      Content(
        modifier = Modifier.padding(innerPadding),
        versions = versions,
        enteredPassword = enteredPassword,
        enteredApiKey = enteredApiKey,
        isLoading = isLoading,
        loginFailure = loginFailure,
        loginMethods = loginMethods,
        selectedLoginMethod = selectedLoginMethod,
        openIdFirstLogin = openIdFirstLogin,
        onAction = onAction,
      )
    }
  }
}

@Composable
private fun Content(
  versions: AktualVersions,
  enteredPassword: Password,
  enteredApiKey: Token,
  isLoading: Boolean,
  loginFailure: LoginResult.Failure?,
  loginMethods: ImmutableList<LoginMethod>,
  selectedLoginMethod: LoginMethod,
  openIdFirstLogin: OpenIdFirstLogin,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().padding(16.dp),
    horizontalAlignment = CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.wrapContentWidth().weight(1f),
      verticalArrangement = Arrangement.spacedBy(16.dp, alignment = Alignment.Top),
      horizontalAlignment = Alignment.Start,
    ) {
      Text(text = Strings.loginTitle, style = typography.headlineLarge)

      Text(
        text = Strings.loginMessage,
        color = colors.tableRowHeaderText,
        style = typography.bodyLarge,
      )

      if (loginMethods.size > 1) {
        LoginMethodPicker(
          modifier = Modifier.fillMaxWidth(),
          methods = loginMethods,
          selectedMethod = selectedLoginMethod,
          onAction = onAction,
        )
      }

      when (selectedLoginMethod) {
        LoginMethod.Password -> {
          PasswordLogin(
            modifier = Modifier.fillMaxWidth(),
            isLoading = isLoading,
            enteredPassword = enteredPassword,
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
            onAction = onAction,
          )
        }

        ApiKey -> {
          ApiKeyLogin(
            modifier = Modifier.fillMaxWidth(),
            isLoading = isLoading,
            enteredApiKey = enteredApiKey,
            onAction = onAction,
          )
        }

        Unknown -> {}
      }

      if (loginFailure != null) {
        LoginFailureText(modifier = Modifier.fillMaxWidth(), result = loginFailure)
      }
    }

    VerticalSpacer(4.dp)

    VersionsText(modifier = Modifier.align(Alignment.End), versions = versions)

    BottomSpacing()
  }
}

@Composable
@PortraitPreview
@LandscapePreview
private fun PreviewLoginScaffold(
  @PreviewParameter(LoginScaffoldProvider::class) params: ColorParams<LoginScaffoldParams>,
) =
  PreviewWithColorParams(params) {
    LoginScaffold(
      versions = versions,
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
)

private val ALL_METHODS = (LoginMethod.entries - LoginMethod.Unknown).toImmutableList()

private class LoginScaffoldProvider :
  ColorParamsProvider<LoginScaffoldParams>(
    LoginScaffoldParams(password = Empty, isLoading = false),
    LoginScaffoldParams(
      password = Dummy,
      isLoading = true,
      loginFailure = InvalidPassword,
    ),
    LoginScaffoldParams(loginMethods = ALL_METHODS, selectedLoginMethod = LoginMethod.Password),
    LoginScaffoldParams(
      loginMethods = ALL_METHODS,
      selectedLoginMethod = Header,
      isLoading = true,
    ),
    LoginScaffoldParams(loginMethods = ALL_METHODS, selectedLoginMethod = OpenId),
    LoginScaffoldParams(loginMethods = ALL_METHODS, selectedLoginMethod = ApiKey),
  )

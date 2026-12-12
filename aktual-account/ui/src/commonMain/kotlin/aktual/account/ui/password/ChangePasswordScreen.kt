package aktual.account.ui.password

import aktual.account.ui.login.MaxContentWidth
import aktual.account.vm.ChangePasswordState
import aktual.account.vm.ChangePasswordViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.Check
import aktual.core.icons.Cloud
import aktual.core.l10n.Strings
import aktual.core.model.AktualVersions
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.nav.BackNavigator
import aktual.core.nav.ListBudgetsNavigator
import aktual.core.nav.SignOutNavigator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BackHandler
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ErrorBanner
import aktual.core.ui.LandscapePreview
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VersionsText
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WarningBanner
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.transparentTopAppBarColors
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.recalculateWindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel

@Composable
fun ChangePasswordScreen(
  navBack: BackNavigator,
  toListBudgets: ListBudgetsNavigator,
  signOut: SignOutNavigator,
  closesBudget: Boolean = false,
  viewModel: ChangePasswordViewModel = metroViewModel(),
) {
  val versions by viewModel.versions.collectAsStateWithLifecycle()
  val currentPassword by viewModel.currentPassword.collectAsStateWithLifecycle()
  val inputPassword1 by viewModel.inputPassword1.collectAsStateWithLifecycle()
  val inputPassword2 by viewModel.inputPassword2.collectAsStateWithLifecycle()
  val canSubmit by viewModel.canSubmit.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val newToken by viewModel.token.collectAsStateWithLifecycle(initialValue = null)

  val token = newToken
  if (token != null) {
    SideEffect(Unit) { toListBudgets() }
  }

  LaunchedEffect(viewModel.signedOut) { viewModel.signedOut.collect { signOut() } }

  // A successful change closes any open budget just before leaving this screen, so going back in
  // between would land on a budget that isn't there
  val isChanging = state is Loading || state is Success
  BackHandler(enabled = isChanging) {}

  ChangePasswordScaffold(
    serverUrl = viewModel.serverUrl,
    closesBudget = closesBudget,
    currentPassword = currentPassword,
    inputPassword1 = inputPassword1,
    inputPassword2 = inputPassword2,
    canSubmit = canSubmit,
    state = state,
    versions = versions,
    onAction = { action ->
      when (action) {
        NavBack -> if (!isChanging) navBack()
        Submit -> viewModel.submit()
        SignIn -> viewModel.signOut()
        LeaveConfirmPassword -> viewModel.onLeaveConfirmPassword()
        is SetCurrentPassword -> viewModel.setCurrentPassword(action.value)
        is SetPassword1 -> viewModel.setPassword1(action.value)
        is SetPassword2 -> viewModel.setPassword2(action.value)
      }
    },
  )
}

@Composable
internal fun ChangePasswordScaffold(
  serverUrl: ServerUrl,
  closesBudget: Boolean,
  currentPassword: Password,
  inputPassword1: Password,
  inputPassword2: Password,
  canSubmit: Boolean,
  state: ChangePasswordState?,
  versions: AktualVersions,
  onAction: OnAction<PasswordAction>,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    topBar = {
      TopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { /* empty */ },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      Column(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding).fillMaxSize()) {
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        ChangePasswordContent(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              // Only pad for the part of the keyboard that's taller than the versions text below
              .recalculateWindowInsets()
              .imePadding()
              .verticalScrollWithBar(scrollState, contentPadding, behindBottomBars = false)
              .wrapContentWidth(CenterHorizontally)
              .widthIn(max = MaxContentWidth)
              .padding(contentPadding)
              .padding(horizontal = 16.dp, vertical = 4.dp),
          serverUrl = serverUrl,
          closesBudget = closesBudget,
          currentPassword = currentPassword,
          inputPassword1 = inputPassword1,
          inputPassword2 = inputPassword2,
          canSubmit = canSubmit,
          state = state,
          onAction = onAction,
        )

        VerticalSpacer(20.dp)

        VersionsText(
          modifier = Modifier.align(Alignment.End).padding(horizontal = 16.dp),
          versions = versions,
        )

        BottomSpacing()
      }
    }
  }
}

@Stable
@Composable
private fun ChangePasswordContent(
  serverUrl: ServerUrl,
  closesBudget: Boolean,
  currentPassword: Password,
  inputPassword1: Password,
  inputPassword2: Password,
  canSubmit: Boolean,
  state: ChangePasswordState?,
  onAction: OnAction<PasswordAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(text = Strings.commonChangePassword, style = typography.headlineLarge)

    VerticalSpacer(10.dp)

    ServerRow(modifier = Modifier.fillMaxWidth(), serverUrl = serverUrl)

    VerticalSpacer(10.dp)

    // Nothing left to warn about once the password has changed
    CapturedAnimatedVisibility(
      visible = state !is Success && state !is SignInFailed,
      enter = BannerEnter,
      exit = BannerExit,
    ) {
      Column {
        WarningBanner(
          modifier = Modifier.fillMaxWidth(),
          text =
            if (closesBudget) {
              Strings.passwordMessage + "\n\n" + Strings.passwordMessageClosesBudget
            } else {
              Strings.passwordMessage
            },
        )
        VerticalSpacer(10.dp)
      }
    }

    ConfirmPasswordForm(
      modifier = Modifier.fillMaxWidth(),
      currentPassword = currentPassword,
      inputPassword1 = inputPassword1,
      inputPassword2 = inputPassword2,
      state = state,
      canSubmit = canSubmit,
      onAction = onAction,
    )

    VerticalSpacer(20.dp)

    val failureMessage = (state as? Failure)?.bannerMessage()
    CapturedAnimatedVisibility(
      visible = failureMessage != null,
      enter = BannerEnter,
      exit = BannerExit,
      content = { failureMessage?.let { message -> ErrorBanner(text = message) } },
    )

    CapturedAnimatedVisibility(
      visible = state is Success,
      enter = BannerEnter,
      exit = BannerExit,
      content = { NoticeBanner(text = Strings.passwordSuccess, icon = AktualIcons.Check) },
    )
  }
}

private val BannerEnter = fadeIn() + expandVertically(expandFrom = Alignment.Top)
private val BannerExit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)

@Composable
private fun ServerRow(serverUrl: ServerUrl, modifier: Modifier = Modifier) =
  CardRow(
    modifier = modifier,
    contentPadding = PaddingValues(12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(24.dp),
      imageVector = AktualIcons.Cloud,
      contentDescription = null,
      tint = colors.pageTextLight,
    )

    Text(
      text = serverUrl.baseUrl,
      style = typography.bodyMedium,
      fontWeight = SemiBold,
      maxLines = 1,
      overflow = Ellipsis,
    )
  }

@Composable
private fun ChangePasswordState.Failure.bannerMessage(): String? =
  when (this) {
    // These show under their field instead
    InvalidPassword,
    InvalidCurrentPassword,
    PasswordsDontMatch -> null
    NetworkFailure -> Strings.passwordFailureNetwork
    OtherFailure -> Strings.passwordFailureOther
    SignInFailed -> Strings.passwordFailureSignIn
    TooManyRequests -> Strings.passwordFailureTooMany
  }

@PortraitPreview
@LandscapePreview
@Composable
private fun PreviewChangePassword(
  @PreviewParameter(ChangePasswordProvider::class) params: ColorParams<ChangePasswordParams>,
) =
  PreviewWithColorParams(params) {
    ChangePasswordScaffold(
      serverUrl = Demo,
      closesBudget = closesBudget,
      currentPassword = currentPassword,
      inputPassword1 = password1,
      inputPassword2 = password2,
      canSubmit = canSubmit,
      state = state,
      versions = Dummy,
      onAction = {},
    )
  }

private data class ChangePasswordParams(
  val currentPassword: Password = Dummy,
  val password1: Password = Dummy,
  val password2: Password = Dummy,
  val canSubmit: Boolean = false,
  val state: ChangePasswordState? = null,
  val closesBudget: Boolean = false,
)

private class ChangePasswordProvider :
  ColorParamsProvider<ChangePasswordParams>(
    ChangePasswordParams(currentPassword = Empty, password1 = Empty, password2 = Empty),
    ChangePasswordParams(canSubmit = true),
    ChangePasswordParams(canSubmit = true, closesBudget = true),
    ChangePasswordParams(state = Loading, canSubmit = true),
    ChangePasswordParams(state = Success, canSubmit = true),
    ChangePasswordParams(state = NetworkFailure, canSubmit = true),
    ChangePasswordParams(state = InvalidCurrentPassword, canSubmit = true),
    ChangePasswordParams(state = SignInFailed, canSubmit = true),
  )

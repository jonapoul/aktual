package aktual.account.ui.password

import aktual.account.vm.BootstrapState
import aktual.account.vm.BootstrapViewModel
import aktual.core.l10n.Strings
import aktual.core.model.AktualVersions
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.nav.BackNavigator
import aktual.core.nav.ListBudgetsNavigator
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.ErrorBanner
import aktual.core.ui.LandscapePreview
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VerticalSpacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel

// Sets the first password on a server that doesn't have one yet
@Composable
fun BootstrapScreen(
  back: BackNavigator,
  toLogin: () -> Unit,
  toListBudgets: ListBudgetsNavigator,
  viewModel: BootstrapViewModel = metroViewModel(),
) {
  val versions by viewModel.versions.collectAsStateWithLifecycle()
  val inputPassword1 by viewModel.inputPassword1.collectAsStateWithLifecycle()
  val inputPassword2 by viewModel.inputPassword2.collectAsStateWithLifecycle()
  val canSubmit by viewModel.canSubmit.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()

  LaunchedEffect(viewModel.loggedIn) { viewModel.loggedIn.collect { toListBudgets() } }

  BootstrapScaffold(
    serverUrl = viewModel.serverUrl,
    inputPassword1 = inputPassword1,
    inputPassword2 = inputPassword2,
    canSubmit = canSubmit,
    state = state,
    versions = versions,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        Submit -> viewModel.submit()
        SignIn -> toLogin()
        LeaveConfirmPassword -> viewModel.onLeaveConfirmPassword()
        is SetPassword1 -> viewModel.setPassword1(action.value)
        is SetPassword2 -> viewModel.setPassword2(action.value)
      }
    },
  )
}

@Composable
internal fun BootstrapScaffold(
  serverUrl: ServerUrl,
  inputPassword1: Password,
  inputPassword2: Password,
  canSubmit: Boolean,
  state: BootstrapState?,
  versions: AktualVersions,
  onAction: OnAction<NewPasswordAction>,
) {
  PasswordScaffold(versions = versions, onBack = { onAction(NavBack) }) {
    BootstrapContent(
      serverUrl = serverUrl,
      inputPassword1 = inputPassword1,
      inputPassword2 = inputPassword2,
      canSubmit = canSubmit,
      state = state,
      onAction = onAction,
    )
  }
}

@Composable
private fun BootstrapContent(
  serverUrl: ServerUrl,
  inputPassword1: Password,
  inputPassword2: Password,
  canSubmit: Boolean,
  state: BootstrapState?,
  onAction: OnAction<NewPasswordAction>,
) {
  val isAlreadySetUp = state is AlreadyBootstrapped
  val canEdit = state !is Loading && !isAlreadySetUp

  Column {
    Text(text = Strings.bootstrapTitle, style = typography.headlineLarge)

    VerticalSpacer(Dimens.Large)

    Text(
      text = Strings.bootstrapMessage,
      color = colors.pageTextLight,
      style = typography.bodyLarge,
    )

    VerticalSpacer(Dimens.VeryLarge)

    ServerRow(modifier = Modifier.fillMaxWidth(), serverUrl = serverUrl)

    VerticalSpacer(Dimens.VeryHuge)

    NewPasswordFields(
      modifier = Modifier.fillMaxWidth(),
      inputPassword1 = inputPassword1,
      inputPassword2 = inputPassword2,
      isEnabled = canEdit,
      isInvalid = state is InvalidPassword,
      isMismatched = state is PasswordsDontMatch,
      canSubmit = canSubmit,
      onAction = onAction,
    )

    VerticalSpacer(Dimens.Huge)

    AktualButton(
      kind = Primary,
      modifier = Modifier.testTag(PasswordTags.SubmitButton).fillMaxWidth(),
      text = if (isAlreadySetUp) Strings.loginSignIn else Strings.bootstrapSubmit,
      isLoading = state is Loading,
      isEnabled = isAlreadySetUp || canSubmit && canEdit,
      onClick = { onAction(if (isAlreadySetUp) SignIn else Submit) },
    )

    val failureMessage = (state as? Failure)?.bannerMessage()
    AnimatedBanner(visible = failureMessage != null) {
      failureMessage?.let { message -> SpacedBanner { ErrorBanner(text = message) } }
    }
  }
}

@Composable
private fun BootstrapState.Failure.bannerMessage(): String? =
  when (this) {
    // These show under their field instead
    InvalidPassword,
    PasswordsDontMatch -> null
    AlreadyBootstrapped -> Strings.bootstrapFailureAlready
    NetworkFailure -> Strings.passwordFailureNetwork
    OtherFailure -> Strings.passwordFailureOther
    TooManyRequests -> Strings.passwordFailureTooMany
  }

@PortraitPreview
@LandscapePreview
@Composable
private fun PreviewBootstrap(
  @PreviewParameter(BootstrapProvider::class) params: ColorParams<BootstrapParams>,
) =
  PreviewWithColorParams(params) {
    BootstrapScaffold(
      serverUrl = Demo,
      inputPassword1 = password1,
      inputPassword2 = password2,
      canSubmit = canSubmit,
      state = state,
      versions = Dummy,
      onAction = {},
    )
  }

private value class BootstrapParams(
  val password1: Password = Dummy,
  val password2: Password = Dummy,
  val canSubmit: Boolean = true,
  val state: BootstrapState? = null,
)

private class BootstrapProvider :
  ColorParamsProvider<BootstrapParams>(
    "Empty" to BootstrapParams(password1 = Empty, password2 = Empty, canSubmit = false),
    "Filled" to BootstrapParams(),
    "Loading" to BootstrapParams(state = Loading),
    "Passwords differ" to BootstrapParams(state = PasswordsDontMatch),
    "Already bootstrapped" to BootstrapParams(state = AlreadyBootstrapped),
    "Network failure" to BootstrapParams(state = NetworkFailure),
  )

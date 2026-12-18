package aktual.account.ui.password

import aktual.account.vm.ChangePasswordState
import aktual.account.vm.ChangePasswordViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.Check
import aktual.core.l10n.Strings
import aktual.core.model.AktualVersions
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.nav.BackNavigator
import aktual.core.nav.ListBudgetsNavigator
import aktual.core.nav.SignOutNavigator
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BackHandler
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.ErrorBanner
import aktual.core.ui.LandscapePreview
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WarningBanner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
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
  PasswordScaffold(versions = versions, onBack = { onAction(NavBack) }) {
    ChangePasswordContent(
      serverUrl = serverUrl,
      closesBudget = closesBudget,
      currentPassword = currentPassword,
      inputPassword1 = inputPassword1,
      inputPassword2 = inputPassword2,
      canSubmit = canSubmit,
      state = state,
      onAction = onAction,
    )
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
) {
  Column {
    Text(text = Strings.commonChangePassword, style = typography.headlineLarge)

    VerticalSpacer(Dimens.VeryLarge)

    ServerRow(modifier = Modifier.fillMaxWidth(), serverUrl = serverUrl)

    // Nothing left to warn about once the password has changed
    AnimatedBanner(visible = state !is Success && state !is SignInFailed) {
      SpacedBanner(gap = Dimens.VeryLarge) {
        WarningBanner(
          modifier = Modifier.fillMaxWidth(),
          text =
            if (closesBudget) {
              Strings.passwordMessage + "\n\n" + Strings.passwordMessageClosesBudget
            } else {
              Strings.passwordMessage
            },
        )
      }
    }

    VerticalSpacer(Dimens.VeryHuge)

    ConfirmPasswordForm(
      modifier = Modifier.fillMaxWidth(),
      currentPassword = currentPassword,
      inputPassword1 = inputPassword1,
      inputPassword2 = inputPassword2,
      state = state,
      canSubmit = canSubmit,
      onAction = onAction,
    )

    val failureMessage = (state as? Failure)?.bannerMessage()
    AnimatedBanner(visible = failureMessage != null) {
      failureMessage?.let { message -> SpacedBanner { ErrorBanner(text = message) } }
    }

    AnimatedBanner(visible = state is Success) {
      SpacedBanner { NoticeBanner(text = Strings.passwordSuccess, icon = AktualIcons.Check) }
    }
  }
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

private value class ChangePasswordParams(
  val currentPassword: Password = Dummy,
  val password1: Password = Dummy,
  val password2: Password = Dummy,
  val canSubmit: Boolean = false,
  val state: ChangePasswordState? = null,
  val closesBudget: Boolean = false,
)

private class ChangePasswordProvider :
  ColorParamsProvider<ChangePasswordParams>(
    "Empty" to ChangePasswordParams(currentPassword = Empty, password1 = Empty, password2 = Empty),
    "Can submit" to ChangePasswordParams(canSubmit = true),
    "Closes budget" to ChangePasswordParams(canSubmit = true, closesBudget = true),
    "Loading" to ChangePasswordParams(state = Loading, canSubmit = true),
    "Success" to ChangePasswordParams(state = Success, canSubmit = true),
    "Network failure" to ChangePasswordParams(state = NetworkFailure, canSubmit = true),
    "Invalid current password" to
      ChangePasswordParams(state = InvalidCurrentPassword, canSubmit = true),
    "Sign in failed" to ChangePasswordParams(state = SignInFailed, canSubmit = true),
  )

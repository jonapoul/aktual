package aktual.account.ui.password

import aktual.account.ui.login.SecretField
import aktual.account.vm.ChangePasswordState
import aktual.core.l10n.Strings
import aktual.core.model.Password
import aktual.core.ui.AktualButton
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Composable
internal fun ConfirmPasswordForm(
  currentPassword: Password,
  inputPassword1: Password,
  inputPassword2: Password,
  state: ChangePasswordState?,
  canSubmit: Boolean,
  onAction: OnAction<PasswordAction>,
  modifier: Modifier = Modifier,
) {
  val newPasswordFocus = remember { FocusRequester() }

  // Once the password has changed, there's nothing left to edit
  val canEdit = state !is Loading && state !is Success && state !is SignInFailed

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Huge)) {
    SecretField(
      label = Strings.passwordInputCurrent,
      initialValue = currentPassword.value,
      placeholderText = null,
      isEnabled = canEdit,
      errorText = Strings.passwordFailureCurrent.takeIf { state is InvalidCurrentPassword },
      hintText = null,
      testTag = PasswordTags.CurrentPassword,
      onValueChange = { value -> onAction(SetCurrentPassword(Password(value))) },
      onGo = { newPasswordFocus.requestFocus() },
      imeAction = Next,
    )

    NewPasswordFields(
      inputPassword1 = inputPassword1,
      inputPassword2 = inputPassword2,
      isEnabled = canEdit,
      isInvalid = state is InvalidPassword,
      isMismatched = state is PasswordsDontMatch,
      canSubmit = canSubmit,
      onAction = onAction,
      focusRequester = newPasswordFocus,
    )

    val isSignInFailed = state is SignInFailed
    AktualButton(
      kind = Primary,
      modifier = Modifier.testTag(PasswordTags.SubmitButton).fillMaxWidth(),
      text = if (isSignInFailed) Strings.loginSignIn else Strings.commonChangePassword,
      isLoading = state is Loading,
      isEnabled = isSignInFailed || canSubmit && canEdit,
      onClick = { onAction(if (isSignInFailed) SignIn else Submit) },
    )
  }
}

@Preview
@Composable
private fun PreviewConfirmPassword(
  @PreviewParameter(ConfirmPasswordProvider::class) params: ColorParams<ConfirmPasswordParams>,
) =
  PreviewWithColorParams(params) {
    ConfirmPasswordForm(
      currentPassword = currentPassword,
      inputPassword1 = password1,
      inputPassword2 = password2,
      state = state,
      canSubmit = canSubmit,
      onAction = {},
    )
  }

private value class ConfirmPasswordParams(
  val currentPassword: Password = Dummy,
  val password1: Password = Dummy,
  val password2: Password = Dummy,
  val state: ChangePasswordState? = null,
  val canSubmit: Boolean = false,
)

private class ConfirmPasswordProvider :
  ColorParamsProvider<ConfirmPasswordParams>(
    "Empty" to ConfirmPasswordParams(currentPassword = Empty, password1 = Empty, password2 = Empty),
    "Can submit" to ConfirmPasswordParams(canSubmit = true),
    "Loading" to ConfirmPasswordParams(state = Loading, canSubmit = true),
    "Invalid current password" to
      ConfirmPasswordParams(state = InvalidCurrentPassword, canSubmit = true),
    "Passwords differ" to ConfirmPasswordParams(state = PasswordsDontMatch, canSubmit = true),
  )

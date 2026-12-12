package aktual.account.ui.password

import aktual.account.ui.login.SecretField
import aktual.account.vm.ChangePasswordState
import aktual.core.l10n.Strings
import aktual.core.model.Password
import aktual.core.ui.AktualButton
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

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
  val confirmPasswordFocus = remember { FocusRequester() }
  var confirmHadFocus by remember { mutableStateOf(false) }

  // Once the password has changed, there's nothing left to edit
  val canEdit = state !is Loading && state !is Success && state !is SignInFailed

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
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

    SecretField(
      label = Strings.passwordInputNew,
      initialValue = inputPassword1.value,
      placeholderText = null,
      isEnabled = canEdit,
      errorText = Strings.passwordFailureEmpty.takeIf { state is InvalidPassword },
      hintText = null,
      testTag = PasswordTags.NewPassword,
      onValueChange = { value -> onAction(SetPassword1(Password(value))) },
      onGo = { confirmPasswordFocus.requestFocus() },
      requestFocus = false,
      focusRequester = newPasswordFocus,
      imeAction = Next,
    )

    SecretField(
      modifier =
        Modifier.onFocusChanged { focus ->
          if (confirmHadFocus && !focus.hasFocus) onAction(LeaveConfirmPassword)
          confirmHadFocus = focus.hasFocus
        },
      label = Strings.passwordInputConfirm,
      initialValue = inputPassword2.value,
      placeholderText = null,
      isEnabled = canEdit,
      errorText = Strings.passwordFailureMatch.takeIf { state is PasswordsDontMatch },
      hintText = null,
      testTag = PasswordTags.ConfirmPassword,
      onValueChange = { value -> onAction(SetPassword2(Password(value))) },
      onGo = { if (canSubmit && canEdit) onAction(Submit) },
      requestFocus = false,
      focusRequester = confirmPasswordFocus,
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

private data class ConfirmPasswordParams(
  val currentPassword: Password = Dummy,
  val password1: Password = Dummy,
  val password2: Password = Dummy,
  val state: ChangePasswordState? = null,
  val canSubmit: Boolean = false,
)

private class ConfirmPasswordProvider :
  ColorParamsProvider<ConfirmPasswordParams>(
    ConfirmPasswordParams(currentPassword = Empty, password1 = Empty, password2 = Empty),
    ConfirmPasswordParams(canSubmit = true),
    ConfirmPasswordParams(state = Loading, canSubmit = true),
    ConfirmPasswordParams(state = InvalidCurrentPassword, canSubmit = true),
    ConfirmPasswordParams(state = PasswordsDontMatch, canSubmit = true),
  )

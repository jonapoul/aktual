package aktual.account.ui.password

import aktual.account.vm.ChangePasswordState
import aktual.core.l10n.Strings
import aktual.core.model.Password
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.checkbox
import aktual.core.ui.keyboardFocusRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun ConfirmPasswordForm(
  currentPassword: Password,
  inputPassword1: Password,
  inputPassword2: Password,
  showPasswords: Boolean,
  state: ChangePasswordState?,
  canSubmit: Boolean,
  onAction: OnAction<PasswordAction>,
  modifier: Modifier = Modifier,
) {
  val keyboard = LocalSoftwareKeyboardController.current
  val focusManager = LocalFocusManager.current
  val isLoading = state is Loading

  if (state is Success) {
    keyboard?.hide()
  }

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    PasswordEntryText(
      modifier = Modifier.fillMaxWidth().focusRequester(keyboardFocusRequester(keyboard)),
      password = currentPassword,
      placeholderText = Strings.passwordInputCurrent,
      showPassword = showPasswords,
      imeAction = Next,
      onValueChange = { pw -> onAction(SetCurrentPassword(pw)) },
      onGo = { focusManager.moveFocus(Next) },
    )

    PasswordEntryText(
      modifier = Modifier.fillMaxWidth(),
      password = inputPassword1,
      placeholderText = Strings.passwordInputNew,
      showPassword = showPasswords,
      imeAction = Next,
      onValueChange = { pw -> onAction(SetPassword1(pw)) },
      onGo = { focusManager.moveFocus(Next) },
    )

    PasswordEntryText(
      modifier = Modifier.fillMaxWidth(),
      password = inputPassword2,
      placeholderText = Strings.passwordInputConfirm,
      showPassword = showPasswords,
      imeAction = Go,
      onValueChange = { pw -> onAction(SetPassword2(pw)) },
      onGo = {
        if (canSubmit) onAction(Submit)
        keyboard?.hide()
      },
    )

    val interactionSource = remember { MutableInteractionSource() }

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable(
            interactionSource = interactionSource,
            indication = ripple(),
            enabled = true,
            onClick = { onAction(SetPasswordsVisible(!showPasswords)) },
          ),
      verticalAlignment = CenterVertically,
    ) {
      Checkbox(
        checked = showPasswords,
        interactionSource = interactionSource,
        onCheckedChange = { onAction(SetPasswordsVisible(!showPasswords)) },
        colors = colors.checkbox(),
      )

      Text(text = Strings.commonShowPassword, fontSize = textSizes.mediumPlus)
    }

    AktualButton(
      kind = Primary,
      modifier = Modifier.fillMaxWidth(),
      text = Strings.commonOk,
      isLoading = isLoading,
      isEnabled = canSubmit,
      onClick = { onAction(Submit) },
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
      showPasswords = showPasswords,
      state = state,
      canSubmit = canSubmit,
      onAction = {},
    )
  }

private data class ConfirmPasswordParams(
  val currentPassword: Password = Dummy,
  val password1: Password = Dummy,
  val password2: Password = Dummy,
  val showPasswords: Boolean = true,
  val state: ChangePasswordState? = null,
  val canSubmit: Boolean = false,
)

private class ConfirmPasswordProvider :
  ColorParamsProvider<ConfirmPasswordParams>(
    ConfirmPasswordParams(
      currentPassword = Empty,
      password1 = Empty,
      password2 = Empty,
      showPasswords = false,
    ),
    ConfirmPasswordParams(showPasswords = true, canSubmit = true),
    ConfirmPasswordParams(state = Loading, canSubmit = true),
  )

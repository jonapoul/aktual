package aktual.account.ui.password

import aktual.account.ui.login.SecretField
import aktual.core.l10n.Strings
import aktual.core.model.Password
import aktual.core.ui.OnAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp

// Takes focus straight away, unless given a focusRequester for something else to pass it on
@Composable
internal fun NewPasswordFields(
  inputPassword1: Password,
  inputPassword2: Password,
  isEnabled: Boolean,
  isInvalid: Boolean,
  isMismatched: Boolean,
  canSubmit: Boolean,
  onAction: OnAction<NewPasswordAction>,
  modifier: Modifier = Modifier,
  focusRequester: FocusRequester? = null,
) {
  val confirmPasswordFocus = remember { FocusRequester() }
  var confirmHadFocus by remember { mutableStateOf(false) }

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
    SecretField(
      label = Strings.passwordInputNew,
      initialValue = inputPassword1.value,
      placeholderText = null,
      isEnabled = isEnabled,
      errorText = Strings.passwordFailureEmpty.takeIf { isInvalid },
      hintText = null,
      testTag = PasswordTags.NewPassword,
      onValueChange = { value -> onAction(SetPassword1(Password(value))) },
      onGo = { confirmPasswordFocus.requestFocus() },
      requestFocus = focusRequester == null,
      focusRequester = focusRequester,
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
      isEnabled = isEnabled,
      errorText = Strings.passwordFailureMatch.takeIf { isMismatched },
      hintText = null,
      testTag = PasswordTags.ConfirmPassword,
      onValueChange = { value -> onAction(SetPassword2(Password(value))) },
      onGo = { if (canSubmit && isEnabled) onAction(Submit) },
      requestFocus = false,
      focusRequester = confirmPasswordFocus,
    )
  }
}

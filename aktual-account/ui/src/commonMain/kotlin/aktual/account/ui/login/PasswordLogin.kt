package aktual.account.ui.login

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Composable
internal fun PasswordLogin(
  isLoading: Boolean,
  enteredPassword: Password,
  isWrongPassword: Boolean,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Huge)) {
    PasswordField(
      label = Strings.loginPasswordLabel,
      hintText = Strings.loginPasswordForgot,
      testTag = Tags.PasswordLoginTextField,
      isLoading = isLoading,
      enteredPassword = enteredPassword,
      isWrongPassword = isWrongPassword,
      onAction = onAction,
    )

    AktualButton(
      kind = Primary,
      modifier = Modifier.testTag(Tags.PasswordLoginButton).fillMaxWidth(),
      text = Strings.loginSignIn,
      isLoading = isLoading,
      isEnabled = enteredPassword != Empty,
      onClick = { onAction(SignIn) },
    )
  }
}

@Composable
internal fun PasswordField(
  label: String,
  hintText: String?,
  testTag: String,
  isLoading: Boolean,
  enteredPassword: Password,
  isWrongPassword: Boolean,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) =
  SecretField(
    modifier = modifier,
    label = label,
    initialValue = enteredPassword.value,
    placeholderText = Strings.commonPassword,
    isEnabled = !isLoading,
    errorText = if (isWrongPassword) Strings.loginFailurePassword else null,
    hintText = hintText,
    testTag = testTag,
    onValueChange = { password -> onAction(EnterPassword(password)) },
    onGo = { onAction(SignIn) },
  )

@Preview
@Composable
private fun PreviewPasswordLogin(
  @PreviewParameter(PasswordLoginProvider::class) params: ColorParams<PasswordLoginParams>,
) =
  PreviewWithColorParams(params) {
    PasswordLogin(
      isLoading = isLoading,
      enteredPassword = password,
      isWrongPassword = isWrongPassword,
      onAction = {},
    )
  }

private value class PasswordLoginParams(
  val isLoading: Boolean,
  val password: Password,
  val isWrongPassword: Boolean = false,
)

private class PasswordLoginProvider :
  ColorParamsProvider<PasswordLoginParams>(
    "Loading" to PasswordLoginParams(password = Dummy, isLoading = true),
    "Filled" to PasswordLoginParams(password = Dummy, isLoading = false),
    "Empty" to PasswordLoginParams(password = Empty, isLoading = false),
    "Wrong password" to
      PasswordLoginParams(password = Dummy, isLoading = false, isWrongPassword = true),
  )

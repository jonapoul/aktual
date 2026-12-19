package aktual.account.ui.login

import aktual.core.l10n.Strings
import aktual.core.model.Token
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
internal fun ApiKeyLogin(
  isLoading: Boolean,
  enteredApiKey: Token,
  isInvalidKey: Boolean,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Huge)) {
    SecretField(
      label = Strings.commonApiKey,
      initialValue = enteredApiKey.value,
      placeholderText = Strings.commonApiKey,
      isEnabled = !isLoading,
      errorText = if (isInvalidKey) Strings.loginFailureApiKey else null,
      hintText = Strings.loginApiKeyHint,
      testTag = Tags.ApiKeyLoginTextField,
      onValueChange = { apiKey -> onAction(EnterApiKey(apiKey)) },
      onGo = { onAction(SignIn) },
    )

    AktualButton(
      kind = Primary,
      modifier = Modifier.testTag(Tags.ApiKeyLoginButton).fillMaxWidth(),
      text = Strings.loginSignIn,
      isLoading = isLoading,
      isEnabled = enteredApiKey.value.isNotEmpty(),
      onClick = { onAction(SignIn) },
    )
  }
}

@Preview
@Composable
private fun PreviewApiKeyLogin(
  @PreviewParameter(ApiKeyLoginProvider::class) params: ColorParams<ApiKeyLoginParams>,
) =
  PreviewWithColorParams(params) {
    ApiKeyLogin(
      isLoading = isLoading,
      enteredApiKey = apiKey,
      isInvalidKey = isInvalidKey,
      onAction = {},
    )
  }

private value class ApiKeyLoginParams(
  val isLoading: Boolean,
  val apiKey: Token,
  val isInvalidKey: Boolean = false,
)

private class ApiKeyLoginProvider :
  ColorParamsProvider<ApiKeyLoginParams>(
    "Loading" to ApiKeyLoginParams(apiKey = Token("actual_abc123"), isLoading = true),
    "Filled" to ApiKeyLoginParams(apiKey = Token("actual_abc123"), isLoading = false),
    "Empty" to ApiKeyLoginParams(apiKey = Token(""), isLoading = false),
    "Invalid key" to
      ApiKeyLoginParams(apiKey = Token("actual_abc123"), isLoading = false, isInvalidKey = true),
  )

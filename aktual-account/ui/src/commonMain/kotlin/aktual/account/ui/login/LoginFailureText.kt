package aktual.account.ui.login

import aktual.account.vm.LoginResult
import aktual.core.l10n.Strings
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ErrorBanner
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Stable
@Composable
internal fun LoginFailureText(
  result: LoginResult.Failure,
  modifier: Modifier = Modifier,
) {
  val errorMessage =
    when (result) {
      is InvalidPassword -> Strings.loginFailurePassword
      is InvalidApiKey -> Strings.loginFailureApiKey
      is TokenExpired -> Strings.loginFailureTokenExpired
      is OpenIdEnforced -> Strings.loginFailureOpenidEnforced
      is OpenIdNotConfigured -> Strings.loginFailureOpenidNotConfigured
      is OpenIdProviderUnreachable -> Strings.loginFailureOpenidProviderUnreachable
      is OpenIdSetupFailed -> Strings.loginFailureOpenidSetupFailed
      is InvalidConfiguration -> Strings.loginFailureInvalidConfiguration
      is InvalidReturnUrl -> Strings.loginFailureInvalidReturnUrl
      is HttpFailure -> Strings.loginFailureHttp(result.code, result.message)
      is NetworkFailure -> Strings.loginFailureNetwork(result.reason)
      is OtherFailure -> Strings.loginFailureOther(result.reason)
    }

  ErrorBanner(modifier = modifier.testTag(Tags.LoginFailureText), text = errorMessage)
}

@Preview
@Composable
private fun PreviewLoginFailureText(
  @PreviewParameter(LoginFailureProvider::class) params: ColorParams<LoginResult.Failure>,
) = PreviewWithColorParams(params) { LoginFailureText(result = this) }

private class LoginFailureProvider :
  ColorParamsProvider<LoginResult.Failure>(
    "Invalid password" to LoginResult.InvalidPassword,
    "Invalid API key" to LoginResult.InvalidApiKey,
    "Token expired" to LoginResult.TokenExpired,
    "OpenID enforced" to LoginResult.OpenIdEnforced,
    "OpenID not configured" to LoginResult.OpenIdNotConfigured,
    "OpenID provider unreachable" to LoginResult.OpenIdProviderUnreachable,
    "OpenID setup failed" to LoginResult.OpenIdSetupFailed,
    "Invalid configuration" to LoginResult.InvalidConfiguration,
    "Invalid return URL" to LoginResult.InvalidReturnUrl,
    "HTTP failure" to LoginResult.HttpFailure(code = 404, message = "Resource not found"),
    "Network failure" to LoginResult.NetworkFailure(reason = "Network problem"),
    "Other failure" to LoginResult.OtherFailure("Something broke"),
  )

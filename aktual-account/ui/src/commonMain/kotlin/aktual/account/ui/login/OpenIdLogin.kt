package aktual.account.ui.login

import aktual.account.vm.OpenIdFirstLogin
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.OpenInNew
import aktual.core.l10n.Strings
import aktual.core.model.Password
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardColumn
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.ErrorBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.WarningBanner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun OpenIdLogin(
  isLoading: Boolean,
  firstLogin: OpenIdFirstLogin,
  enteredPassword: Password,
  isWrongPassword: Boolean,
  redirectUrl: String?,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Huge)) {
    if (firstLogin == CheckFailed) {
      ErrorBanner(modifier = Modifier.fillMaxWidth(), text = Strings.loginOpenidCheckFailed)
    }

    if (firstLogin == First || firstLogin == FirstWithPassword) {
      WarningBanner(modifier = Modifier.fillMaxWidth(), text = Strings.loginOpenidFirstOwner)
    }

    if (firstLogin == FirstWithPassword) {
      PasswordField(
        label = Strings.loginOpenidPasswordLabel,
        hintText = null,
        testTag = Tags.OpenIdLoginPasswordField,
        isLoading = isLoading || redirectUrl != null,
        enteredPassword = enteredPassword,
        isWrongPassword = isWrongPassword,
        onAction = onAction,
      )
    }

    if (redirectUrl != null) {
      WaitingForBrowser(redirectUrl = redirectUrl, onAction = onAction)
    } else if (firstLogin == CheckFailed) {
      AktualButton(
        kind = Primary,
        modifier = Modifier.testTag(Tags.OpenIdLoginRetryButton).fillMaxWidth(),
        text = Strings.commonRetry,
        onClick = { onAction(RetryOpenIdCheck) },
      )
    } else {
      AktualButton(
        kind = Primary,
        modifier = Modifier.testTag(Tags.OpenIdLoginButton).fillMaxWidth(),
        text = Strings.loginOpenidContinue,
        icon = MaterialIcons.OpenInNew,
        isLoading = isLoading || firstLogin == Checking,
        isEnabled = firstLogin != FirstWithPassword || enteredPassword != Empty,
        onClick = { onAction(SignIn) },
      )
    }
  }
}

@Composable
private fun WaitingForBrowser(
  redirectUrl: String,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  CardColumn(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    AktualProgressIndicator(size = 24.dp, color = colors.pageTextLight)

    Text(
      text = Strings.loginOpenidWaiting,
      style = typography.bodyMedium,
      fontWeight = SemiBold,
    )

    Text(
      text = Strings.loginOpenidWaitingMessage,
      style = typography.bodySmall,
      color = colors.pageTextLight,
      textAlign = Center,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Large)) {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonCancel,
        onClick = { onAction(CancelOpenId) },
      )

      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.loginOpenidOpenAgain,
        onClick = { onAction(OpenUrl(redirectUrl)) },
      )
    }
  }
}

@Preview
@Composable
private fun PreviewOpenIdLogin(
  @PreviewParameter(OpenIdLoginProvider::class) params: ColorParams<OpenIdLoginParams>,
) =
  PreviewWithColorParams(params) {
    OpenIdLogin(
      isLoading = isLoading,
      firstLogin = firstLogin,
      enteredPassword = Empty,
      isWrongPassword = false,
      redirectUrl = redirectUrl,
      onAction = {},
    )
  }

private data class OpenIdLoginParams(
  val isLoading: Boolean,
  val firstLogin: OpenIdFirstLogin,
  val redirectUrl: String? = null,
)

private class OpenIdLoginProvider :
  ColorParamsProvider<OpenIdLoginParams>(
    "Not first" to OpenIdLoginParams(isLoading = false, firstLogin = NotFirst),
    "Loading" to OpenIdLoginParams(isLoading = true, firstLogin = NotFirst),
    "Check failed" to OpenIdLoginParams(isLoading = false, firstLogin = CheckFailed),
    "First" to OpenIdLoginParams(isLoading = false, firstLogin = First),
    "First with password" to OpenIdLoginParams(isLoading = false, firstLogin = FirstWithPassword),
    "Redirect URL" to
      OpenIdLoginParams(isLoading = false, firstLogin = NotFirst, redirectUrl = "https://a.b"),
  )

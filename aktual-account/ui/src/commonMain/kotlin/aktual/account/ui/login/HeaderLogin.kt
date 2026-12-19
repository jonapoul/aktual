package aktual.account.ui.login

import aktual.core.icons.AktualIcons
import aktual.core.icons.ExclamationOutline
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardColumn
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun HeaderLogin(
  isLoading: Boolean,
  hasFailure: Boolean,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  SideEffect(Unit) { onAction(SignIn) }

  CardColumn(modifier = modifier.fillMaxWidth()) {
    if (hasFailure && !isLoading) {
      HeaderFailed(onAction)
    } else {
      HeaderChecking()
    }
  }
}

@Composable
private fun HeaderChecking() =
  Row(
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    AktualProgressIndicator(size = 24.dp, color = colors.pageTextLight)

    Column {
      Text(
        text = Strings.loginHeaderChecking,
        style = typography.bodyMedium,
        fontWeight = SemiBold,
      )

      Text(
        text = Strings.loginHeaderCheckingMessage,
        style = typography.bodySmall,
        color = colors.pageTextLight,
      )
    }
  }

@Composable
private fun HeaderFailed(onAction: OnAction<LoginAction>) =
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
      Icon(
        modifier = Modifier.size(20.dp),
        imageVector = AktualIcons.ExclamationOutline,
        contentDescription = null,
        tint = colors.errorText,
      )

      Text(
        text = Strings.loginHeaderFailed,
        style = typography.bodySmall,
        color = colors.errorText,
      )
    }

    AktualButton(
      modifier = Modifier.fillMaxWidth(),
      kind = Primary,
      text = Strings.commonRetry,
      onClick = { onAction(SignIn) },
    )
  }

@Preview
@Composable
private fun PreviewHeaderLogin(
  @PreviewParameter(HeaderLoginProvider::class) params: ColorParams<HeaderLoginParams>,
) =
  PreviewWithColorParams(params) {
    HeaderLogin(isLoading = isLoading, hasFailure = hasFailure, onAction = {})
  }

private value class HeaderLoginParams(
  val isLoading: Boolean = false,
  val hasFailure: Boolean = false,
)

private class HeaderLoginProvider :
  ColorParamsProvider<HeaderLoginParams>(
    "Loading" to HeaderLoginParams(isLoading = true, hasFailure = false),
    "Failure" to HeaderLoginParams(isLoading = false, hasFailure = true),
  )

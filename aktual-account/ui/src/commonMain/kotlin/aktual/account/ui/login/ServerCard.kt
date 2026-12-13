package aktual.account.ui.login

import aktual.account.vm.ServerStatus
import aktual.core.icons.AktualIcons
import aktual.core.icons.Cloud
import aktual.core.icons.CloudCheck
import aktual.core.icons.CloudWarning
import aktual.core.l10n.Strings
import aktual.core.model.ServerUrl
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun ServerCard(
  serverUrl: ServerUrl?,
  status: ServerStatus,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  CardRow(
    modifier = modifier,
    contentPadding =
      PaddingValues(
        start = Dimens.VeryLarge,
        top = Dimens.Large,
        end = Dimens.Medium,
        bottom = Dimens.Large,
      ),
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(24.dp),
      imageVector =
        when (status) {
          Checking -> AktualIcons.Cloud
          Connected -> AktualIcons.CloudCheck
          Unreachable -> AktualIcons.CloudWarning
        },
      contentDescription = null,
      tint = if (status == Unreachable) colors.errorText else colors.pageTextLight,
    )

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = serverUrl?.baseUrl.orEmpty(),
        style = typography.bodyMedium,
        fontWeight = SemiBold,
        maxLines = 1,
        overflow = Ellipsis,
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
        verticalAlignment = CenterVertically,
      ) {
        if (status == Checking) {
          AktualProgressIndicator(size = 12.dp, color = colors.pageTextLight)
        }

        Text(
          text =
            when (status) {
              Checking -> Strings.loginServerChecking
              Connected -> Strings.loginServerConnected
              Unreachable -> Strings.loginServerUnreachable
            },
          style = typography.labelMedium,
          color = if (status == Unreachable) colors.errorText else colors.pageTextLight,
        )
      }
    }

    if (status == Unreachable) {
      AktualButton(
        kind = Bare,
        text = Strings.commonRetry,
        onClick = { onAction(RetryConnection) },
      )
    }

    AktualButton(
      modifier = Modifier.testTag(Tags.ChangeServerButton),
      kind = Bare,
      text = Strings.loginServerChange,
      onClick = { onAction(ChangeServer) },
    )
  }
}

@Preview
@Composable
private fun PreviewServerCard(
  @PreviewParameter(ServerCardProvider::class) params: ColorParams<ServerStatus>,
) =
  PreviewWithColorParams(params) {
    ServerCard(
      serverUrl = ServerUrl(protocol = Https, baseUrl = "budget.example.com"),
      status = this,
      onAction = {},
    )
  }

private class ServerCardProvider :
  ColorParamsProvider<ServerStatus>(Checking, Connected, Unreachable)

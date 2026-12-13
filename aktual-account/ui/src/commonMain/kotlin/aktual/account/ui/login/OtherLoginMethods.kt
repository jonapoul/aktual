package aktual.account.ui.login

import aktual.core.l10n.Strings
import aktual.core.model.LoginMethod
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun OtherLoginMethods(
  methods: ImmutableList<LoginMethod>,
  onAction: OnAction<LoginAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      verticalAlignment = CenterVertically,
    ) {
      HorizontalDivider(modifier = Modifier.weight(1f), color = colors.tableBorder)
      Text(
        text = Strings.loginOtherMethods,
        style = typography.labelLarge,
        color = colors.pageTextLight,
      )
      HorizontalDivider(modifier = Modifier.weight(1f), color = colors.tableBorder)
    }

    methods.fastForEach { method ->
      AktualButton(
        modifier = Modifier.fillMaxWidth(),
        text = method.otherMethodText(),
        onClick = { onAction(SelectLoginMethod(method)) },
      )
    }
  }
}

@Composable
private fun LoginMethod.otherMethodText(): String =
  when (this) {
    Password -> Strings.loginUsePassword
    Header -> Strings.loginUseHeader
    OpenId -> Strings.loginUseOpenid
    ApiKey -> Strings.loginUseApiKey
    Unknown -> Strings.commonUnknown
  }

@Preview
@Composable
private fun PreviewOtherLoginMethods(
  @PreviewParameter(OtherLoginMethodsProvider::class)
  params: ColorParams<ImmutableList<LoginMethod>>,
) = PreviewWithColorParams(params) { OtherLoginMethods(methods = this, onAction = {}) }

private class OtherLoginMethodsProvider :
  ColorParamsProvider<ImmutableList<LoginMethod>>(
    persistentListOf(ApiKey),
    persistentListOf(Password, OpenId, ApiKey),
  )

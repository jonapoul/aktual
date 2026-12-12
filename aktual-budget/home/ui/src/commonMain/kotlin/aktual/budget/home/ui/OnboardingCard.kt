package aktual.budget.home.ui

import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

// Stands in for every card when the budget has nothing to show yet
@Composable
internal fun OnboardingCard(onAction: OnAction<HomeAction>, modifier: Modifier = Modifier) {
  HomeCard(modifier = modifier) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = CardPadding, vertical = Dimens.Large),
      horizontalAlignment = CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    ) {
      Text(
        modifier = Modifier.semantics { heading() },
        text = Strings.homeOnboardingTitle,
        style = typography.titleMedium,
        fontWeight = SemiBold,
        textAlign = Center,
      )

      Text(
        text = Strings.homeOnboardingMessage,
        style = typography.bodyMedium,
        color = colors.textTertiary,
        textAlign = Center,
      )

      AktualButton(
        kind = Primary,
        text = Strings.commonAddAccount,
        onClick = { onAction(AddAccount) },
      )
    }
  }
}

@Preview
@Composable
private fun PreviewOnboardingCard(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    OnboardingCard(modifier = Modifier.padding(Dimens.Huge), onAction = {})
  }

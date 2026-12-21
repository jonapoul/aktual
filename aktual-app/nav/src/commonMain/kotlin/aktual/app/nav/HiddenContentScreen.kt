package aktual.app.nav

import aktual.core.icons.AktualIcons
import aktual.core.icons.ViewHide
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WithCompositionLocals
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Covers the app while it's shown in the system's app switcher. */
@Composable
fun HiddenContent(viewModel: RootViewModel, modifier: Modifier = Modifier) {
  val colors by viewModel.colors.collectAsStateWithLifecycle()
  WithCompositionLocals { AktualTheme(colors) { HiddenContentScreen(modifier) } }
}

@Composable
internal fun HiddenContentScreen(modifier: Modifier = Modifier) {
  Column(
    // Custom themes can have a translucent background, which would show the content underneath
    modifier =
      modifier
        .fillMaxSize()
        .background(colors.backgroundPage.copy(alpha = 1f))
        .padding(Dimens.Huge),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = CenterHorizontally,
  ) {
    Icon(
      modifier = Modifier.size(64.dp),
      imageVector = AktualIcons.ViewHide,
      contentDescription = null,
      tint = colors.textSecondary,
    )

    VerticalSpacer(Dimens.VeryLarge)

    Text(
      text = Strings.appContentHidden,
      fontSize = textSizes.large,
      fontWeight = W500,
      textAlign = Center,
      color = colors.textSecondary,
    )
  }
}

@Preview
@Composable
private fun PreviewHiddenContentScreen(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { HiddenContentScreen() }

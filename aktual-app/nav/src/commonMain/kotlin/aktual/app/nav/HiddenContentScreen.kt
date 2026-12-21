package aktual.app.nav

import aktual.core.icons.AktualIcons
import aktual.core.icons.ViewHide
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WavyBackground
import aktual.core.ui.WithCompositionLocals
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
  Box(
    // Opaque even if a custom theme's background isn't, so the content never shows through
    modifier = modifier.fillMaxSize().background(colors.backgroundPage.copy(alpha = 1f)),
    contentAlignment = Center,
  ) {
    WavyBackground()
    HiddenMessage()
  }
}

// Bigger than the app's usual sizes, since the app switcher shrinks it
@Composable
private fun HiddenMessage(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.safeDrawingPadding().padding(Dimens.Huge),
    horizontalAlignment = CenterHorizontally,
  ) {
    CircledIcon(AktualIcons.ViewHide, size = 128.dp, iconSize = 72.dp)

    VerticalSpacer(Dimens.VeryHuge)

    Text(
      text = Strings.appContentHiddenTitle,
      style = typography.headlineLarge,
      fontWeight = W600,
      textAlign = Center,
      color = colors.text,
    )

    VerticalSpacer(Dimens.VeryLarge)

    Text(
      text = Strings.appContentHiddenMessage,
      fontSize = textSizes.large,
      textAlign = Center,
      color = colors.text,
    )
  }
}

@Preview
@Composable
private fun PreviewHiddenContentScreen(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { HiddenContentScreen() }

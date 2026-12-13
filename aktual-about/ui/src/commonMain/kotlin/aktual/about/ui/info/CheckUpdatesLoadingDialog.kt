package aktual.about.ui.info

import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualAlertDialogContent
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParameters
import aktual.core.ui.DialogTextButton
import aktual.core.ui.HorizontalSpacer
import aktual.core.ui.NoScreenshot
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun CheckUpdatesLoadingDialog(
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualAlertDialog(
    modifier = modifier,
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    onDismissRequest = onCancel,
    content = { CheckUpdatesLoadingDialogContent(onCancel = onCancel) },
  )
}

@Composable
internal fun CheckUpdatesLoadingDialogContent(
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualAlertDialogContent(
    modifier = modifier,
    title = null,
    content = {
      Row(
        modifier = Modifier.padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = CenterVertically,
      ) {
        AktualProgressIndicator()

        HorizontalSpacer(15.dp)

        Text(text = Strings.infoCheckingUpdatesLoading)
      }
    },
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onCancel)
    },
  )
}

@NoScreenshot
@Preview
@Composable
private fun PreviewCheckUpdatesContent(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { CheckUpdatesLoadingDialogContent(onCancel = {}) }

package aktual.account.components

import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualAlertDialogContent
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParameters
import aktual.core.ui.DialogTextButton
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

// The server still stores the password with the legacy hash, and signing in again upgrades it
@Composable
fun PasswordWarningDialog(
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualAlertDialog(
    modifier = modifier,
    onDismissRequest = onDismiss,
    content = { PasswordWarningDialogContent(onSignOut = onSignOut, onDismiss = onDismiss) },
  )
}

@Composable
private fun PasswordWarningDialogContent(
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualAlertDialogContent(
    modifier = modifier,
    title = Strings.passwordWarningTitle,
    icon = AktualIcons.AlertTriangle,
    highlight = colors.warningText,
    content = { Text(text = Strings.passwordWarningMessage) },
    buttons = {
      DialogTextButton(text = Strings.passwordWarningCancel, onClick = onDismiss)
      DialogTextButton(text = Strings.passwordWarningSignOut, kind = Primary, onClick = onSignOut)
    },
  )
}

@Preview
@Composable
private fun PreviewPasswordWarningDialog(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { PasswordWarningDialogContent(onSignOut = {}, onDismiss = {}) }

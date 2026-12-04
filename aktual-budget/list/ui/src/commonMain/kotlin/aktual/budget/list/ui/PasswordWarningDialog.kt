package aktual.budget.list.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualAlertDialogContent
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParameters
import aktual.core.ui.DialogTextButton
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Composable
internal fun PasswordWarningButton(
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  var showDialog by remember { mutableStateOf(false) }

  AktualIconButton(
    kind = Normal,
    modifier = modifier,
    onClick = { showDialog = true },
    imageVector = AktualIcons.AlertTriangle,
    contentDescription = Strings.listBudgetsPasswordWarning,
  )

  if (showDialog) {
    PasswordWarningDialog(
      onSignOut = {
        showDialog = false
        onAction(SignOut)
      },
      onDismiss = { showDialog = false },
    )
  }
}

@Composable
private fun PasswordWarningDialog(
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
    title = Strings.listBudgetsPasswordWarning,
    icon = AktualIcons.AlertTriangle,
    highlight = colors.warningText,
    content = { Text(text = Strings.listBudgetsPasswordWarningMessage) },
    buttons = {
      DialogTextButton(text = Strings.listBudgetsPasswordWarningCancel, onClick = onDismiss)
      DialogTextButton(
        text = Strings.listBudgetsPasswordWarningSignOut,
        kind = Primary,
        onClick = onSignOut,
      )
    },
  )
}

@Preview
@Composable
private fun PreviewPasswordWarningDialog(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { PasswordWarningDialogContent(onSignOut = {}, onDismiss = {}) }

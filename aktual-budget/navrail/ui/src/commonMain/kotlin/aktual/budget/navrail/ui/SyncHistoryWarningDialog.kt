package aktual.budget.navrail.ui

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

// Ref packages/desktop-client/src/components/warnings/useSyncHistoryWarning.tsx
@Composable
internal fun SyncHistoryWarningDialog(
  onResetSync: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualAlertDialog(
    modifier = modifier,
    onDismissRequest = onDismiss,
    content = { SyncHistoryWarningDialogContent(onResetSync = onResetSync, onDismiss = onDismiss) },
  )
}

@Composable
private fun SyncHistoryWarningDialogContent(
  onResetSync: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualAlertDialogContent(
    modifier = modifier,
    title = Strings.syncHistoryWarningTitle,
    icon = AktualIcons.AlertTriangle,
    highlight = colors.warningText,
    content = { Text(text = Strings.syncHistoryWarningMessage) },
    buttons = {
      DialogTextButton(text = Strings.commonNotNow, onClick = onDismiss)
      DialogTextButton(
        text = Strings.syncHistoryWarningReset,
        kind = Primary,
        onClick = onResetSync,
      )
    },
  )
}

@Preview
@Composable
private fun PreviewSyncHistoryWarningDialog(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) = PreviewWithColors(colors) { SyncHistoryWarningDialogContent(onResetSync = {}, onDismiss = {}) }

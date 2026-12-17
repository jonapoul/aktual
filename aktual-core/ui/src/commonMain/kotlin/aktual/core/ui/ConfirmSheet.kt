package aktual.core.ui

import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

/**
 * Asks before something that can't be undone, or that needs a warning first. [onConfirm] runs once
 * the sheet has hidden, followed by [onDismiss].
 */
@Composable
fun ConfirmSheet(
  title: String,
  message: String,
  confirmText: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  confirmKind: ButtonKind = Destructive,
) =
  HostedSheet(onDismiss = onDismiss) {
    ConfirmSheetContent(
      title = title,
      message = message,
      confirmText = confirmText,
      confirmKind = confirmKind,
      onConfirm = { close(onConfirm) },
      onCancel = { close() },
    )
  }

@Composable
private fun ConfirmSheetContent(
  title: String,
  message: String,
  confirmText: String,
  confirmKind: ButtonKind,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) =
  SheetPage(
    title = title,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = confirmKind,
        text = confirmText,
        onClick = onConfirm,
      )
    },
  ) {
    Text(text = message, style = typography.bodyMedium)
  }

@Preview
@Composable
private fun PreviewConfirmSheet(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ConfirmSheetContent(
      title = "Delete Personal Budget?",
      message = "This deletes the copy on this device",
      confirmText = "Delete",
      confirmKind = Destructive,
      onConfirm = {},
      onCancel = {},
    )
  }

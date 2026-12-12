package aktual.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A bottom sheet editing one value, with cancel and confirm buttons along the bottom. It opens
 * fully expanded, so it stays above the keyboard as it grows to fit it. Inside a [SheetHost],
 * confirming closes the whole sheet while cancelling only closes this page.
 */
@Composable
fun EditorSheet(
  title: String,
  cancelText: String,
  confirmText: String,
  canConfirm: Boolean,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  content: @Composable EditorSheetScope.() -> Unit,
) {
  HostedSheet(onDismiss = onDismiss) {
    SheetPage(
      modifier = modifier,
      title = title,
      subtitle = subtitle,
      buttons = {
        AktualButton(
          modifier = Modifier.weight(1f),
          text = cancelText,
          variant = Secondary,
          onClick = { close {} },
        )
        AktualButton(
          kind = Primary,
          modifier = Modifier.weight(1f),
          text = confirmText,
          isEnabled = canConfirm,
          onClick = { dismiss(onConfirm) },
        )
      },
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(Dimens.Large)) {
        EditorSheetScope(column = this, hide = ::dismiss).content()
      }
    }
  }
}

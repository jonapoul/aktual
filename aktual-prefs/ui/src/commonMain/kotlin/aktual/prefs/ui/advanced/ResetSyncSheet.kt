package aktual.prefs.ui.advanced

import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun ResetSyncSheet(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  AktualModalBottomSheet(onDismissRequest = onDismiss) {
    ResetSyncSheetContent(onConfirm = onConfirm, onDismiss = onDismiss)
  }
}

@Composable
private fun ResetSyncSheetContent(
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = Dimens.Huge).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    Text(
      modifier = Modifier.semantics { heading() },
      text = Strings.settingsAdvancedResetSyncTitle,
      style = typography.headlineSmall,
    )

    Text(
      text = Strings.settingsAdvancedResetSyncMessage,
      style = typography.bodyLarge,
      color = colors.pageTextLight,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Large)) {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.settingsAdvancedResetSyncCancel,
        kind = Normal,
        variant = Secondary,
        onClick = onDismiss,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.settingsAdvancedResetSyncConfirm,
        kind = Destructive,
        onClick = onConfirm,
      )
    }
  }
}

@Preview
@Composable
private fun PreviewResetSyncSheet(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors, isModal = true) {
    ResetSyncSheetContent(onConfirm = {}, onDismiss = {})
  }

package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronLeft
import aktual.core.icons.Delete
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Like [SheetHost], but shows its pages in a panel beside the content instead of a bottom sheet,
 * for wide windows. It shows as soon as it's composed, so animate it in and out from outside. Back
 * goes back on a sub-page, and closes the panel otherwise.
 */
@Composable
fun SidePanelHost(
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable (host: SheetHostState) -> Unit,
) {
  val latestOnDismiss by rememberUpdatedState(onDismiss)
  val host = remember {
    SheetHostState { then ->
      then()
      latestOnDismiss()
    }
  }

  val onBack = host.onBack
  BackHandler { onBack?.invoke() ?: host.dismiss() }
  Row(modifier = modifier.fillMaxHeight()) {
    VerticalDivider(thickness = 1.dp, color = colors.modalBorder)
    ProvideSurfaceColor(colors.modalBackground) {
      Column(modifier = Modifier.fillMaxHeight().background(colors.modalBackground)) {
        Row(modifier = Modifier.fillMaxWidth().padding(Dimens.Medium)) {
          if (onBack != null) {
            AktualIconButton(
              modifier = Modifier.testTag(Tags.SheetBack),
              imageVector = AktualIcons.CheveronLeft,
              contentDescription = Strings.navBack,
              onClick = onBack,
            )
          }
          Spacer(Modifier.weight(1f))
          AktualIconButton(
            imageVector = AktualIcons.Delete,
            contentDescription = Strings.commonClose,
            onClick = host.dismiss,
          )
        }
        Column(modifier = Modifier.weight(1f).slidePages(host)) {
          CompositionLocalProvider(LocalSheetHost provides host) { content(host) }
        }
        BottomSpacing()
      }
    }
  }
}

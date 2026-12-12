package aktual.core.ui

import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The layout of a page in a bottom sheet: a title, the content, then a row of buttons. It scrolls
 * when it doesn't fit.
 */
@Composable
fun SheetPage(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  buttons: (@Composable RowScope.() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .verticalScrollWithBar()
        .padding(horizontal = Dimens.Huge)
        .padding(bottom = Dimens.Huge),
    verticalArrangement = Arrangement.spacedBy(Dimens.Huge),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
      Text(text = title, style = typography.headlineSmall)
      if (subtitle != null) {
        Text(
          text = subtitle.redacted(),
          style = typography.bodyMedium,
          color = colors.textTertiary,
        )
      }
    }

    content()

    if (buttons != null) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
        content = buttons,
      )
    }
  }
}

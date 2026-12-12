package aktual.users.ui

import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Chip
import aktual.core.ui.ChipColors
import aktual.core.ui.ChipDefaults
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment.Companion.Center
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight.Companion.W600
import androidx.compose.ui.unit.dp

// Pieces shared by the user directory and user access screens

@Composable
internal fun UserAvatar(name: String, modifier: Modifier = Modifier, isEnabled: Boolean = true) {
  Box(
    modifier = modifier.size(AvatarSize).background(colors.border, CircleShape),
    contentAlignment = Center,
  ) {
    Text(
      text = name.take(1).uppercase(),
      style = typography.titleMedium,
      color = if (isEnabled) colors.pillText else colors.textTertiary,
    )
  }
}

@Composable
internal fun UserChip(
  text: String,
  chipColors: ChipColors = ChipDefaults.colors(background = colors.border),
) = Chip(text = text, size = Small, textStyle = ChipTextStyle, colors = chipColors)

@Composable
internal fun UsersSheetPage(
  title: String,
  buttons: @Composable RowScope.() -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) =
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScrollWithBar()
        .padding(horizontal = SheetPadding)
        .padding(bottom = SheetPadding),
    verticalArrangement = Arrangement.spacedBy(SheetSpacing),
  ) {
    Text(text = title, style = typography.headlineSmall)
    content()
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(ButtonSpacing),
      content = buttons,
    )
  }

@Composable
internal fun HintText(text: String) =
  Text(text = text, style = typography.bodySmall, color = colors.textTertiary)

@Composable
internal fun ErrorText(text: String) =
  Text(text = text, style = typography.bodySmall, color = colors.errorText)

internal val ChipTextStyle
  @Composable @ReadOnlyComposable get() = typography.labelMedium

internal val NameStyle
  @Composable @ReadOnlyComposable get() = typography.bodyLarge.copy(fontWeight = W600)

internal val UserNameStyle
  @Composable @ReadOnlyComposable get() = typography.bodySmall

internal val RowPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)
internal val AvatarSize = 36.dp

private val SheetPadding = 16.dp
private val SheetSpacing = 16.dp
private val ButtonSpacing = 12.dp

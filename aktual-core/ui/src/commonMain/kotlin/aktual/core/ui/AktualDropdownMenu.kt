package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Check
import aktual.core.ui.AktualTheme.colors
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemShapes
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties

@Composable
fun AktualDropdownMenu(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  offset: DpOffset = DpOffset(0.dp, 0.dp),
  scrollState: ScrollState = rememberScrollState(),
  properties: PopupProperties = PopupProperties(focusable = true),
  content: @Composable ColumnScope.() -> Unit,
) {
  val dialogBlurState = LocalDialogBlurState.current
  if (expanded) {
    DisposableEffect(Unit) {
      dialogBlurState.activeDialogCount++
      onDispose { dialogBlurState.activeDialogCount-- }
    }
  }

  DropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    offset = offset,
    scrollState = scrollState,
    properties = properties,
    containerColor = colors.menuBackground,
    content = content,
  )
}

@Composable
fun AktualDropdownMenuItem(
  text: @Composable () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: @Composable (() -> Unit)? = null,
  trailingIcon: @Composable (() -> Unit)? = null,
  enabled: Boolean = true,
  contentPadding: PaddingValues = MenuDefaults.DropdownMenuItemContentPadding,
  interactionSource: MutableInteractionSource? = remember { MutableInteractionSource() },
  color: Color = colors.menuItemText,
) {
  val colors = colors.dropDownMenuItem(color)
  val textColor = if (enabled) colors.textColor else colors.disabledTextColor
  DropdownMenuItem(
    text = {
      // DropdownMenu sets LocalTextStyle to labelLarge, which has an explicit color
      // (pageTextSubdued). Override it so MenuItemColors.textColor takes effect.
      ProvideTextStyle(LocalTextStyle.current.copy(color = textColor)) { text() }
    },
    onClick = onClick,
    modifier = modifier,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    enabled = enabled,
    colors = colors,
    contentPadding = contentPadding,
    interactionSource = interactionSource,
  )
}

@Composable
fun AktualDropdownMenuItem(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  trailingIcon: ImageVector? = null,
  enabled: Boolean = true,
  contentPadding: PaddingValues = MenuDefaults.DropdownMenuItemContentPadding,
  interactionSource: MutableInteractionSource? = remember { MutableInteractionSource() },
  // Tints the text and icons, e.g. colors.errorText for a destructive item
  color: Color = colors.menuItemText,
) {
  AktualDropdownMenuItem(
    text = { Text(text) },
    onClick = onClick,
    modifier = modifier,
    leadingIcon = leadingIcon?.let { { Icon(it, text) } },
    trailingIcon = trailingIcon?.let { { Icon(it, text) } },
    enabled = enabled,
    contentPadding = contentPadding,
    interactionSource = interactionSource,
    color = color,
  )
}

// One option of a single choice menu
@Composable
fun AktualSelectableDropdownMenuItem(
  isSelected: Boolean,
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = colors.selectableDropDownMenuItem()
  SelectableDropdownMenuItem(
    selected = isSelected,
    onClick = onClick,
    text = { MenuItemText(text, colors.textColor) },
    shapes = MENU_ITEM_SHAPES,
    modifier = modifier,
    selectedLeadingIcon = { Icon(AktualIcons.Check, contentDescription = null) },
    colors = colors,
  )
}

// An on/off option
@Composable
fun AktualCheckableDropdownMenuItem(
  isChecked: Boolean,
  text: String,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = colors.selectableDropDownMenuItem()
  CheckableDropdownMenuItem(
    checked = isChecked,
    onCheckedChange = onCheckedChange,
    text = { MenuItemText(text, colors.textColor) },
    shapes = MENU_ITEM_SHAPES,
    modifier = modifier,
    checkedLeadingIcon = { Icon(AktualIcons.Check, contentDescription = null) },
    colors = colors,
  )
}

@Composable
private fun MenuItemText(text: String, color: Color) =
  Text(text = text, style = LocalTextStyle.current.copy(color = color))

private val MENU_ITEM_SHAPES = MenuItemShapes(shape = CardShape, selectedShape = CardShape)

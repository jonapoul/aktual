package aktual.core.ui

import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

/**
 * One choice in a list of options, with a leading radio button. The chosen row gets the subtle
 * accent. Put the rows in a `Modifier.selectableGroup()` column.
 */
@Composable
fun RadioOptionRow(
  text: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) =
  RadioOptionRow(
    isSelected = isSelected,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
  ) {
    Text(text)
  }

/**
 * [RadioOptionRow] with any [content] after the radio button. A plain `Text` in it takes the row's
 * colour and weight. With [showRadioButton] false the row is a plain button with no radio, for
 * lists where tapping an option does something other than picking it.
 */
@Composable
fun RadioOptionRow(
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  showRadioButton: Boolean = true,
  content: @Composable RowScope.() -> Unit,
) {
  val isChosen = isSelected && enabled
  val background by animateColorAsState(if (isChosen) colors.accentSubtle else Transparent)
  val textColor =
    when {
      !enabled -> colors.textTertiary
      isChosen -> colors.accentSubtleText
      else -> colors.text
    }
  val textStyle =
    typography.bodyLarge.copy(color = textColor, fontWeight = if (isChosen) Medium else null)

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = MinRowHeight)
        .clip(CardShape)
        .background(background)
        .then(
          if (showRadioButton) {
            Modifier.selectable(
              selected = isSelected,
              enabled = enabled,
              role = Role.RadioButton,
              onClick = onClick,
            )
          } else {
            Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
          },
        )
        .padding(horizontal = RowPadding, vertical = Dimens.Medium),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(RowPadding),
  ) {
    if (showRadioButton) {
      RadioButton(
        selected = isSelected,
        onClick = null,
        enabled = enabled,
        colors = colors.radioButton(),
      )
    }
    CompositionLocalProvider(
      LocalContentColor provides textColor,
      LocalTextStyle provides textStyle,
    ) {
      content()
    }
  }
}

private val MinRowHeight = 48.dp
private val RowPadding = Dimens.Large

// A radio button without its own click handler is 20dp plus 2dp padding on each side
private val RadioSize = 24.dp

/** Start padding that lines content up with a [RadioOptionRow]'s text */
val RadioOptionTextInset = RowPadding + RadioSize + RowPadding

@Preview
@Composable
private fun PreviewRadioOptionRow(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    Column(Modifier.selectableGroup()) {
      RadioOptionRow(text = "Selected", isSelected = true, onClick = {})
      RadioOptionRow(text = "Not selected", isSelected = false, onClick = {})
      RadioOptionRow(text = "Disabled", isSelected = false, enabled = false, onClick = {})
    }
  }

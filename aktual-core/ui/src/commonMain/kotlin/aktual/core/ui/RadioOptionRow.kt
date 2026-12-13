package aktual.core.ui

import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
) {
  val isChosen = isSelected && enabled
  val background by animateColorAsState(if (isChosen) colors.accentSubtle else Transparent)
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = MinRowHeight)
        .clip(CardShape)
        .background(background)
        .selectable(
          selected = isSelected,
          enabled = enabled,
          role = Role.RadioButton,
          onClick = onClick,
        )
        .padding(horizontal = RowPadding, vertical = Dimens.Medium),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(RowPadding),
  ) {
    RadioButton(
      selected = isSelected,
      onClick = null,
      enabled = enabled,
      colors = colors.radioButton(),
    )
    Text(
      text = text,
      style = typography.bodyLarge,
      color =
        when {
          !enabled -> colors.textTertiary
          isChosen -> colors.accentSubtleText
          else -> colors.text
        },
      fontWeight = if (isChosen) Medium else null,
    )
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

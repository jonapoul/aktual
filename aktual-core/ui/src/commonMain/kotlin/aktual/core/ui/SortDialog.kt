package aktual.core.ui

import aktual.budget.model.SortDirection
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
fun <F> SortDialog(
  fields: ImmutableList<F>,
  field: F,
  direction: SortDirection,
  fieldLabel: @Composable (F) -> String,
  onConfirm: (F, SortDirection) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedField by remember { mutableStateOf(field) }
  var selectedDirection by remember { mutableStateOf(direction) }

  AktualAlertDialog(
    modifier = modifier,
    title = Strings.commonSort,
    onDismissRequest = onDismiss,
    buttons = {
      DialogTextButton(
        kind = Primary,
        text = Strings.commonApply,
        onClick = { onConfirm(selectedField, selectedDirection) },
      )
    },
  ) {
    SortSection(
      label = Strings.sortField,
      options = fields,
      selected = selectedField,
      name = fieldLabel,
      onSelect = { selectedField = it },
    )

    VerticalSpacer(Dimens.Medium)

    SortSection(
      label = Strings.sortDirection,
      options = SortDirection.Entries,
      selected = selectedDirection,
      name = { it.label() },
      onSelect = { selectedDirection = it },
    )
  }
}

@Composable
internal fun <T> ColumnScope.SortSection(
  label: String,
  options: ImmutableList<T>,
  selected: T,
  name: @Composable (T) -> String,
  onSelect: (T) -> Unit,
) {
  Text(
    modifier = Modifier.fillMaxWidth(),
    text = label,
    style = typography.labelLarge,
    color = colors.textTertiary,
  )

  Column(Modifier.fillMaxWidth().selectableGroup()) {
    for (option in options) {
      SortOptionRow(
        isSelected = option == selected,
        onClick = { onSelect(option) },
        name = name(option),
      )
    }
  }
}

@Composable
private fun SortOptionRow(isSelected: Boolean, onClick: () -> Unit, name: String) {
  val background by animateColorAsState(if (isSelected) colors.accentSubtle else Transparent)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = MinRowHeight)
        .clip(CardShape)
        .background(background)
        .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton)
        .padding(horizontal = Dimens.Large, vertical = Dimens.Medium),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
  ) {
    RadioButton(selected = isSelected, onClick = null, colors = colors.radioButton())
    Text(
      text = name,
      style = typography.bodyLarge,
      color = if (isSelected) colors.accentSubtleText else Unspecified,
      fontWeight = if (isSelected) Medium else null,
    )
  }
}

private val MinRowHeight = 48.dp

@Composable
internal fun SortDirection.label(): String =
  when (this) {
    Ascending -> Strings.commonAscending
    Descending -> Strings.commonDescending
  }

@Preview
@Composable
private fun PreviewSortDialog(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    SortDialog(
      fields = persistentListOf("Name", "Date"),
      field = "Name",
      direction = Ascending,
      fieldLabel = { it },
      onConfirm = { _, _ -> },
      onDismiss = {},
    )
  }

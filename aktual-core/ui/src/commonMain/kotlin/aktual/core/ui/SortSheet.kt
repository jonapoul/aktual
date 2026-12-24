package aktual.core.ui

import aktual.budget.model.SortDirection
import aktual.core.l10n.Strings
import aktual.theme.Colors
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// Applies each choice straight away, unlike SortDialog
@Composable
fun <F> SortSheet(
  fields: ImmutableList<F>,
  field: F,
  direction: SortDirection,
  fieldLabel: @Composable (F) -> String,
  onChange: (F, SortDirection) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  // In the order they're listed
  directions: ImmutableList<SortDirection> = SortDirection.Entries,
  directionLabel: @Composable (SortDirection) -> String = { it.label() },
) {
  AktualModalBottomSheet(modifier = modifier, onDismissRequest = onDismiss) {
    SortSheetContent(
      fields = fields,
      field = field,
      direction = direction,
      fieldLabel = fieldLabel,
      onChange = onChange,
      directions = directions,
      directionLabel = directionLabel,
    )
  }
}

@Composable
internal fun <F> SortSheetContent(
  fields: ImmutableList<F>,
  field: F,
  direction: SortDirection,
  fieldLabel: @Composable (F) -> String,
  onChange: (F, SortDirection) -> Unit,
  modifier: Modifier = Modifier,
  directions: ImmutableList<SortDirection> = SortDirection.Entries,
  directionLabel: @Composable (SortDirection) -> String = { it.label() },
) =
  SheetPage(modifier = modifier, title = Strings.commonSort) {
    Column {
      SortSection(
        label = Strings.sortField,
        options = fields,
        selected = field,
        name = fieldLabel,
        onSelect = { onChange(it, direction) },
      )
    }

    Column {
      SortSection(
        label = Strings.sortDirection,
        options = directions,
        selected = direction,
        name = directionLabel,
        onSelect = { onChange(field, it) },
      )
    }
  }

@Preview
@Composable
private fun PreviewSortSheet(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors, isModal = true) {
    SortSheetContent(
      fields = persistentListOf("Name", "Date"),
      field = "Name",
      direction = Descending,
      fieldLabel = { it },
      onChange = { _, _ -> },
    )
  }

@Preview
@Composable
private fun PreviewSortSheetCustomDirections(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors, isModal = true) {
    SortSheetContent(
      fields = persistentListOf("Name", "Date"),
      field = "Date",
      direction = Descending,
      fieldLabel = { it },
      onChange = { _, _ -> },
      directions = persistentListOf(SortDirection.Descending, SortDirection.Ascending),
      directionLabel = { if (it == Descending) "Newest first" else "Oldest first" },
    )
  }

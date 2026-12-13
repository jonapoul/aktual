package aktual.budget.reports.ui.report

import aktual.budget.reports.ui.Tags
import aktual.budget.rules.components.QuerySheet
import aktual.core.ui.RadioOptionRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList

// Picks one of [options], applied straight away. Options the report can't use are greyed out
@Composable
internal fun <T> OptionSheet(
  title: String,
  options: ImmutableList<T>,
  selected: T,
  isEnabled: (T) -> Boolean,
  label: @Composable (T) -> String,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  QuerySheet(title = title, onDismiss = onDismiss) {
    Column(modifier = Modifier.selectableGroup()) {
      options.fastForEach { option ->
        RadioOptionRow(
          modifier = Modifier.testTag(Tags.CustomOption),
          text = label(option),
          isSelected = option == selected,
          enabled = isEnabled(option),
          onClick = { onSelect(option) },
        )
      }
    }
  }
}

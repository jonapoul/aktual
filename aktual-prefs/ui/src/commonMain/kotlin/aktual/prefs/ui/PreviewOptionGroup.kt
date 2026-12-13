package aktual.prefs.ui

import aktual.core.ui.ColorParameters
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RadioOptionRow
import aktual.prefs.components.PreferenceGroup
import aktual.prefs.vm.ListPreference
import aktual.theme.Colors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Radio list of options, each row showing an optional [preview] of what that option produces, so
 * options can be compared at a glance instead of hiding behind a dropdown.
 */
@Composable
internal fun <T : Any> PreviewOptionGroup(
  title: String,
  preference: ListPreference<T>,
  label: @Composable (T) -> String,
  modifier: Modifier = Modifier,
  preview: (@Composable (T) -> Unit)? = null,
) {
  if (!preference.visible) return
  PreviewOptionGroup(
    title = title,
    options = preference.options,
    selected = preference.value,
    onSelect = preference.onChange,
    label = label,
    modifier = modifier,
    enabled = preference.enabled,
    preview = preview,
  )
}

@Composable
internal fun <T : Any> PreviewOptionGroup(
  title: String,
  options: ImmutableList<T>,
  selected: T,
  onSelect: (T) -> Unit,
  label: @Composable (T) -> String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  preview: (@Composable (T) -> Unit)? = null,
) {
  PreferenceGroup(title = title, modifier = modifier, enabled = enabled) {
    Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
      options.fastForEach { option ->
        PreviewOptionRow(
          label = label(option),
          isSelected = option == selected,
          enabled = enabled,
          onClick = { onSelect(option) },
          preview = preview?.let { p -> { p(option) } },
        )
      }
    }
  }
}

@Composable
private fun PreviewOptionRow(
  label: String,
  isSelected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  preview: (@Composable () -> Unit)?,
) =
  RadioOptionRow(isSelected = isSelected, enabled = enabled, onClick = onClick) {
    preview?.invoke()
    Text(text = label, modifier = Modifier.weight(1f))
  }

@Preview
@Composable
private fun PreviewPreviewOptionGroup(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    PreviewOptionGroup(
      title = "Number format",
      options = persistentListOf("1,234.56", "1.234,56", "1 234,56"),
      selected = "1.234,56",
      onSelect = {},
      label = { it },
    )
  }

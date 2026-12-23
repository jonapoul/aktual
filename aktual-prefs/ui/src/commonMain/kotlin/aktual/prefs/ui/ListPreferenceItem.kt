package aktual.prefs.ui

import aktual.prefs.components.ListPreferenceItem
import aktual.prefs.vm.ListPreference
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
internal fun <E : Enum<E>> ListPreferenceItem(
  preference: ListPreference<E>,
  optionString: @Composable (E) -> String,
  optionSuffix: @Composable ((E) -> Unit)?,
  title: String,
  subtitle: String?,
  icon: ImageVector?,
  modifier: Modifier = Modifier,
  includeBackground: Boolean = true,
  searchPlaceholder: String? = null,
  searchTerms: (E) -> List<String> = { emptyList() },
  optionPrefix: (@Composable (E) -> Unit)? = null,
) {
  if (!preference.visible) return
  ListPreferenceItem(
    value = preference.value,
    options = preference.options,
    enabled = preference.enabled,
    onValueChange = preference.onChange,
    optionString = optionString,
    optionSuffix = optionSuffix,
    title = title,
    subtitle = subtitle,
    icon = icon,
    modifier = modifier,
    includeBackground = includeBackground,
    searchPlaceholder = searchPlaceholder,
    searchTerms = searchTerms,
    optionPrefix = optionPrefix,
  )
}

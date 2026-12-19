package aktual.prefs.vm.inspect.search

import aktual.prefs.vm.inspect.ThemeProperty
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface SearchThemeState {
  value object NoQuery : SearchThemeState

  value object NoResults : SearchThemeState

  value class Results(val query: String, val properties: ImmutableList<ThemeProperty>) :
    SearchThemeState
}

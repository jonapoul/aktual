package aktual.prefs.ui.inspect

import aktual.prefs.vm.inspect.PropertySorting
import aktual.prefs.vm.inspect.ThemeProperty
import androidx.compose.ui.graphics.Color

internal sealed interface InspectThemeAction

internal value object NavBack : InspectThemeAction

internal value object OpenSearch : InspectThemeAction

internal value object OpenRepo : InspectThemeAction

internal value object Retry : InspectThemeAction

internal value object ShowSortSheet : InspectThemeAction

internal value object DismissSortSheet : InspectThemeAction

@JvmInline internal value class SetSorting(val sorting: PropertySorting) : InspectThemeAction

internal value object ShowDuplicateDialog : InspectThemeAction

@JvmInline internal value class ConfirmDuplicate(val name: String) : InspectThemeAction

internal value object ShowDeleteDialog : InspectThemeAction

internal value object ConfirmDelete : InspectThemeAction

@JvmInline internal value class EditProperty(val property: ThemeProperty) : InspectThemeAction

internal value class SetColor(val name: String, val color: Color) : InspectThemeAction

internal value object DismissDialog : InspectThemeAction

package aktual.prefs.ui.inspect.search

internal sealed interface SearchThemeAction

internal value object NavBack : SearchThemeAction

@JvmInline internal value class SetQuery(val query: String) : SearchThemeAction

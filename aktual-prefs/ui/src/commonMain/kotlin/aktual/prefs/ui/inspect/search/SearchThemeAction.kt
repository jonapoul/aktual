package aktual.prefs.ui.inspect.search

import kotlin.jvm.JvmInline

internal sealed interface SearchThemeAction

internal data object NavBack : SearchThemeAction

@JvmInline internal value class SetQuery(val query: String) : SearchThemeAction

package aktual.prefs.ui.search

import aktual.prefs.vm.search.SettingsSearchResult

internal sealed interface SearchSettingsAction

internal value object NavBack : SearchSettingsAction

@JvmInline internal value class SetQuery(val query: String) : SearchSettingsAction

@JvmInline
internal value class OpenSetting(val setting: SettingsSearchResult) : SearchSettingsAction

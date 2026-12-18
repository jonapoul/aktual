package aktual.about.ui.licenses

import aktual.about.vm.LicenseSorting

internal sealed interface LicensesAction

internal value object NavBack : LicensesAction

internal value object Reload : LicensesAction

internal value object OpenSearch : LicensesAction

internal value object CloseSearch : LicensesAction

@JvmInline internal value class SetQuery(val query: String) : LicensesAction

internal value object ShowSortSheet : LicensesAction

internal value object DismissSortSheet : LicensesAction

@JvmInline internal value class SetSorting(val sorting: LicenseSorting) : LicensesAction

@JvmInline internal value class LaunchUrl(val url: String) : LicensesAction

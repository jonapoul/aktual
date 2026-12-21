package aktual.apilog.ui

import aktual.apilog.ApiClient
import aktual.apilog.vm.ApiCallFilters
import aktual.core.nav.ApiCallNavRoute
import aktual.core.nav.ApiCallNavigator
import aktual.core.nav.ApiCallsNavRoute
import aktual.core.nav.ApiCallsNavigator
import aktual.core.nav.ApiStatsNavRoute
import aktual.core.nav.ApiStatsNavigator
import aktual.core.nav.BackNavigator
import aktual.core.nav.DiagnosticsSettingsNavigator
import aktual.core.nav.NavEntryContributor
import aktual.core.nav.NavStack
import aktual.di.AppScope
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.ContributesIntoSet
import kotlinx.collections.immutable.toImmutableSet

@ContributesIntoSet(AppScope::class)
class ApiLogNavEntryContributor : NavEntryContributor {
  override fun EntryProviderScope<NavKey>.contribute(stack: NavStack<NavKey>) {
    entry<ApiCallsNavRoute> { route ->
      ApiCallsScreen(
        back = BackNavigator(stack),
        toSettings = DiagnosticsSettingsNavigator(stack),
        toCall = ApiCallNavigator(stack),
        toStats = ApiStatsNavigator(stack),
        initialFilters = route.filters(),
      )
    }

    entry<ApiCallNavRoute> { route -> ApiCallScreen(id = route.id, back = BackNavigator(stack)) }

    entry<ApiStatsNavRoute> {
      ApiStatsScreen(back = BackNavigator(stack), toCalls = ApiCallsNavigator(stack))
    }
  }
}

private fun ApiCallsNavRoute.filters() =
  ApiCallFilters(
    clients = ApiClient.entries.filter { it.name == client }.toImmutableSet(),
    query = endpoint.orEmpty(),
  )

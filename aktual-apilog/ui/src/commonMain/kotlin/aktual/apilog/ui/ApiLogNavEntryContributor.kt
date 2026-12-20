package aktual.apilog.ui

import aktual.core.nav.ApiCallNavRoute
import aktual.core.nav.ApiCallNavigator
import aktual.core.nav.ApiCallsNavRoute
import aktual.core.nav.BackNavigator
import aktual.core.nav.DiagnosticsSettingsNavigator
import aktual.core.nav.NavEntryContributor
import aktual.core.nav.NavStack
import aktual.di.AppScope
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.ContributesIntoSet

@ContributesIntoSet(AppScope::class)
class ApiLogNavEntryContributor : NavEntryContributor {
  override fun EntryProviderScope<NavKey>.contribute(stack: NavStack<NavKey>) {
    entry<ApiCallsNavRoute> {
      ApiCallsScreen(
        back = BackNavigator(stack),
        toSettings = DiagnosticsSettingsNavigator(stack),
        toCall = ApiCallNavigator(stack),
      )
    }

    entry<ApiCallNavRoute> { route -> ApiCallScreen(id = route.id, back = BackNavigator(stack)) }
  }
}

package aktual.about.ui

import aktual.about.ui.info.InfoScreen
import aktual.about.ui.licenses.LicensesScreen
import aktual.about.ui.licenses.search.SearchLicensesScreen
import aktual.about.ui.logs.LogDayScreen
import aktual.about.ui.logs.LogsScreen
import aktual.about.ui.storage.ManageStorageScreen
import aktual.about.vm.StorageNavEvent
import aktual.core.nav.BackNavigator
import aktual.core.nav.BudgetNavRailNavRoute
import aktual.core.nav.CrashReportsNavigator
import aktual.core.nav.InfoNavRoute
import aktual.core.nav.LicensesNavRoute
import aktual.core.nav.LicensesNavigator
import aktual.core.nav.LogDayNavRoute
import aktual.core.nav.LogDayNavigator
import aktual.core.nav.LogsNavRoute
import aktual.core.nav.LogsNavigator
import aktual.core.nav.ManageStorageNavRoute
import aktual.core.nav.ManageStorageNavigator
import aktual.core.nav.NavEntryContributor
import aktual.core.nav.NavStack
import aktual.core.nav.SearchLicensesNavRoute
import aktual.core.nav.SearchLicensesNavigator
import aktual.di.AppScope
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.ContributesIntoSet

@ContributesIntoSet(AppScope::class)
class AboutNavEntryContributor : NavEntryContributor {
  override fun EntryProviderScope<NavKey>.contribute(stack: NavStack<NavKey>) {
    entry<InfoNavRoute> {
      InfoScreen(
        back = BackNavigator(stack),
        toLicenses = LicensesNavigator(stack),
        toManageStorage = ManageStorageNavigator(stack),
        toLogs = LogsNavigator(stack),
        toCrashReports = CrashReportsNavigator(stack),
      )
    }

    entry<LogsNavRoute> { LogsScreen(back = BackNavigator(stack), toDay = LogDayNavigator(stack)) }

    entry<LogDayNavRoute> { route -> LogDayScreen(date = route.date, back = BackNavigator(stack)) }

    entry<LicensesNavRoute> {
      LicensesScreen(back = BackNavigator(stack), toSearch = SearchLicensesNavigator(stack))
    }

    entry<SearchLicensesNavRoute> { SearchLicensesScreen(BackNavigator(stack)) }

    entry<ManageStorageNavRoute> {
      ManageStorageScreen(
        navBack = BackNavigator(stack),
        toLogs = LogsNavigator(stack),
        onStorageNavEvent = { event -> adjustStackIfInvalidated(stack, event) },
      )
    }
  }

  private fun adjustStackIfInvalidated(stack: NavStack<NavKey>, event: StorageNavEvent) {
    when (event) {
      is ActiveBudgetCleared -> stack.removeIf { it is BudgetNavRailNavRoute }

      is PreferencesCleared,
      is AllFilesCleared -> {
        // remove all backstack screens, because we don't have a token or server URL any more
        for (i in stack.lastIndex - 1 downTo 0) {
          stack.removeAt(i)
        }
      }
    }

    stack.log()
  }
}

package aktual.budget.list.ui

import aktual.core.nav.BackNavigator
import aktual.core.nav.BudgetNavRailNavigator
import aktual.core.nav.ChangePasswordNavigator
import aktual.core.nav.CreateBudgetNavRoute
import aktual.core.nav.CreateBudgetNavigator
import aktual.core.nav.InfoNavigator
import aktual.core.nav.ListBudgetsNavRoute
import aktual.core.nav.MetricsNavigator
import aktual.core.nav.NavEntryContributor
import aktual.core.nav.NavStack
import aktual.core.nav.ServerUrlNavigator
import aktual.core.nav.SettingsNavigator
import aktual.core.nav.SignOutNavigator
import aktual.core.nav.UsersNavigator
import aktual.core.ui.LoadingScreenIfNull
import aktual.di.AppScope
import aktual.di.RunLevelState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.ContributesIntoSet

@ContributesIntoSet(AppScope::class)
class BudgetListNavEntryContributor internal constructor(private val runLevelState: RunLevelState) :
  NavEntryContributor {
  override fun EntryProviderScope<NavKey>.contribute(stack: NavStack<NavKey>) {
    entry<ListBudgetsNavRoute> {
      val loggedInGraph by remember { runLevelState.loggedIn() }.collectAsState(initial = null)

      LoadingScreenIfNull(loggedInGraph) {
        ListBudgetsScreen(
          toInfo = InfoNavigator(stack),
          toChangePassword = ChangePasswordNavigator(stack),
          toSettings = SettingsNavigator(stack),
          toMetrics = MetricsNavigator(stack),
          toUsers = UsersNavigator(stack),
          logOut = ServerUrlNavigator(stack),
          signOut = SignOutNavigator(stack),
          toCreateBudget = CreateBudgetNavigator(stack),
          toBudget = BudgetNavRailNavigator(stack),
        )
      }
    }

    entry<CreateBudgetNavRoute> {
      val loggedInGraph by remember { runLevelState.loggedIn() }.collectAsState(initial = null)

      LoadingScreenIfNull(loggedInGraph) {
        CreateBudgetScreen(back = BackNavigator(stack), toBudget = BudgetNavRailNavigator(stack))
      }
    }
  }
}

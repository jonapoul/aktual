package aktual.budget.navrail.ui

import aktual.budget.demo.DemoBudget
import aktual.core.nav.AdvancedSettingsNavRoute
import aktual.core.nav.BudgetNavRailNavRoute
import aktual.core.nav.ChangePasswordNavRoute
import aktual.core.nav.InfoNavRoute
import aktual.core.nav.ListBudgetsNavRoute
import aktual.core.nav.NavEntryContributor
import aktual.core.nav.NavStack
import aktual.core.nav.ServerUrlNavRoute
import aktual.core.nav.SettingsNavRoute
import aktual.core.nav.UsersNavRoute
import aktual.core.nav.replaceAllWithLogin
import aktual.core.ui.LoadingScreenIfNull
import aktual.di.AppCoroutineScope
import aktual.di.AppScope
import aktual.di.RunLevelController
import aktual.di.RunLevelState
import aktual.prefs.AppPreferences
import aktual.prefs.delete
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.ContributesIntoSet
import kotlinx.coroutines.launch

@ContributesIntoSet(AppScope::class)
class BudgetNavRailNavEntryContributor
internal constructor(
  private val runLevelState: RunLevelState,
  private val runLevelController: RunLevelController,
  private val appPreferences: AppPreferences,
  private val demoBudget: DemoBudget,
  private val scope: AppCoroutineScope,
) : NavEntryContributor {
  override fun EntryProviderScope<NavKey>.contribute(stack: NavStack<NavKey>) {
    entry<BudgetNavRailNavRoute> {
      val budgetGraph by remember { runLevelState.budget() }.collectAsState(initial = null)

      LoadingScreenIfNull(budgetGraph) {
        BudgetNavRail(
          appStack = stack,
          onAction = { action ->
            when (action) {
              LogOut -> stack.replaceAll(ServerUrlNavRoute)
              SignOut -> signOut(stack)
              SwitchFile -> switchFile(stack)
              ExitDemo -> exitDemo(stack)
              Settings -> stack.push(SettingsNavRoute)
              OpenUsers -> stack.push(UsersNavRoute)
              ChangePassword -> stack.push(ChangePasswordNavRoute(closesBudget = true))
              About -> stack.push(InfoNavRoute)
              is ResetSync -> stack.push(AdvancedSettingsNavRoute(action.highlight))
            }
          },
        )
      }
    }
  }

  // Leaving the budget closes it, so nothing outside it (like settings) acts as if it's still open.
  // Forgetting it means the next launch starts on the budget list too
  private fun switchFile(stack: NavStack<NavKey>) {
    stack.replaceAll(ListBudgetsNavRoute)
    runLevelController.onBudgetClosed()
    scope.launch { appPreferences.lastOpenedBudgetId.delete() }
  }

  // Keeps the server, and drops the open budget along with the logged-in graph
  private fun signOut(stack: NavStack<NavKey>) {
    stack.replaceAllWithLogin()
    scope.launch {
      appPreferences.token.delete()
      runLevelController.onLoggedOut()
    }
  }

  private fun exitDemo(stack: NavStack<NavKey>) {
    scope.launch { demoBudget.close() }
    stack.replaceAll(ServerUrlNavRoute)
  }
}

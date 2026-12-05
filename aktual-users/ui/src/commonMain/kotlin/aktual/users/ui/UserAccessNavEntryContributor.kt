package aktual.users.ui

import aktual.core.nav.BackNavigator
import aktual.core.nav.BudgetEntryScope
import aktual.core.nav.BudgetNavEntryContributor
import aktual.core.nav.BudgetNavKey
import aktual.core.nav.ListBudgetsNavRoute
import aktual.core.nav.NavStack
import aktual.core.nav.UserAccessNavRoute
import aktual.di.AppCoroutineScope
import aktual.di.BudgetScope
import aktual.di.RunLevelController
import aktual.prefs.AppPreferences
import aktual.prefs.delete
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.ContributesIntoSet
import kotlinx.coroutines.launch

@ContributesIntoSet(BudgetScope::class)
class UserAccessNavEntryContributor
internal constructor(
  private val runLevelController: RunLevelController,
  private val appPreferences: AppPreferences,
  private val scope: AppCoroutineScope,
) : BudgetNavEntryContributor {
  override fun BudgetEntryScope.contribute(
    stack: NavStack<BudgetNavKey>,
    appStack: NavStack<NavKey>,
  ) {
    budgetEntry<UserAccessNavRoute> {
      UserAccessScreen(back = BackNavigator(stack), closeBudget = { closeBudget(appStack) })
    }
  }

  // After giving the budget away the server won't sync it, so leave it like switching budgets does
  private fun closeBudget(appStack: NavStack<NavKey>) {
    appStack.replaceAll(ListBudgetsNavRoute)
    runLevelController.onBudgetClosed()
    scope.launch { appPreferences.lastOpenedBudgetId.delete() }
  }
}

package aktual.account.ui

import aktual.account.ui.login.LoginScreen
import aktual.account.ui.password.BootstrapScreen
import aktual.account.ui.password.ChangePasswordScreen
import aktual.account.ui.url.ServerUrlScreen
import aktual.core.nav.BackNavigator
import aktual.core.nav.BootstrapNavRoute
import aktual.core.nav.BootstrapNavigator
import aktual.core.nav.BudgetNavRailNavigator
import aktual.core.nav.ChangePasswordNavRoute
import aktual.core.nav.InfoNavigator
import aktual.core.nav.ListBudgetsNavigator
import aktual.core.nav.LoginNavRoute
import aktual.core.nav.LoginNavigator
import aktual.core.nav.NavEntryContributor
import aktual.core.nav.NavStack
import aktual.core.nav.ServerUrlNavRoute
import aktual.core.nav.ServerUrlNavigator
import aktual.core.nav.SettingsNavigator
import aktual.core.nav.SignOutNavigator
import aktual.core.nav.replaceAllWithLogin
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
class AccountNavEntryContributor internal constructor(private val runLevelState: RunLevelState) :
  NavEntryContributor {
  override fun EntryProviderScope<NavKey>.contribute(stack: NavStack<NavKey>) {
    entry<ChangePasswordNavRoute> { route ->
      ChangePasswordScreen(
        navBack = BackNavigator(stack),
        toListBudgets = ListBudgetsNavigator(stack),
        signOut = SignOutNavigator(stack),
        closesBudget = route.closesBudget,
      )
    }

    entry<LoginNavRoute> { route ->
      val serverChosenGraph by remember {
        runLevelState.serverChosen()
      }
        .collectAsState(initial = null)

      LoadingScreenIfNull(serverChosenGraph) {
        LoginScreen(
          back = BackNavigator(stack),
          toServerUrl = ServerUrlNavigator(stack),
          toBootstrap = BootstrapNavigator(stack),
          toListBudgets = ListBudgetsNavigator(stack),
          toSettings = SettingsNavigator(stack),
          sessionEnded = route.sessionEnded,
        )
      }
    }

    entry<BootstrapNavRoute> {
      val serverChosenGraph by remember {
        runLevelState.serverChosen()
      }
        .collectAsState(initial = null)

      LoadingScreenIfNull(serverChosenGraph) {
        BootstrapScreen(
          back = BackNavigator(stack),
          toLogin = { stack.replaceAllWithLogin() },
          toListBudgets = ListBudgetsNavigator(stack),
        )
      }
    }

    entry<ServerUrlNavRoute> {
      ServerUrlScreen(
        toLogin = LoginNavigator(stack),
        toBootstrap = BootstrapNavigator(stack),
        toInfo = InfoNavigator(stack),
        toBudget = BudgetNavRailNavigator(stack),
        toSettings = SettingsNavigator(stack),
      )
    }
  }
}

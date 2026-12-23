package aktual.core.nav

import aktual.di.AppScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A screen in the open budget that can be opened from outside the app, in the order shown. */
enum class BudgetShortcut(val route: BudgetNavKey) {
  AddTransaction(CreateTransactionNavRoute()),
  Reports(ReportsListNavRoute),
  Accounts(ManageAccountsNavRoute),
}

/** The shortcut the user has picked but that isn't open yet, such as while the app is locked. */
@Inject
@SingleIn(AppScope::class)
class BudgetShortcuts {
  private val mutablePending = MutableStateFlow<BudgetShortcut?>(null)
  val pending: StateFlow<BudgetShortcut?> = mutablePending.asStateFlow()

  fun request(shortcut: BudgetShortcut) = mutablePending.update { shortcut }

  fun clear() = mutablePending.update { null }
}

/** Goes back to [route] if it's already in the stack, keeping its state. False if it isn't. */
fun <T : NavKey> NavStack<T>.popTo(route: T): Boolean {
  val index = lastIndexOf(route)
  if (index == -1) return false
  while (lastIndex > index) removeAt(lastIndex)
  return true
}

package aktual.core.nav

import androidx.compose.runtime.mutableStateListOf
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class BudgetShortcutsTest {
  private val stack =
    NavStackImpl<BudgetNavKey>(
      appCloser = null,
      stack = mutableStateListOf(TransactionsNavRoute, ManageAccountsNavRoute, ListTagsNavRoute),
    )

  @Test
  fun `Keep the last shortcut until it's opened`() = runTest {
    val shortcuts = BudgetShortcuts()
    shortcuts.pending.test {
      assertThat(awaitItem()).isNull()
      shortcuts.request(Accounts)
      assertThat(awaitItem()).isEqualTo(Accounts)
      shortcuts.request(Reports)
      assertThat(awaitItem()).isEqualTo(Reports)
      shortcuts.clear()
      assertThat(awaitItem()).isNull()
    }
  }

  @Test
  fun `Pop to a route already in the stack`() {
    assertThat(stack.popTo(ManageAccountsNavRoute)).isTrue()
    assertThat(stack.toList()).containsExactly(TransactionsNavRoute, ManageAccountsNavRoute)
  }

  @Test
  fun `Popping to a missing route leaves the stack alone`() {
    assertThat(stack.popTo(CreateTransactionNavRoute())).isFalse()
    assertThat(stack.toList())
      .containsExactly(TransactionsNavRoute, ManageAccountsNavRoute, ListTagsNavRoute)
  }
}

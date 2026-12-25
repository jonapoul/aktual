package aktual.budget.transactions.vm

import aktual.budget.model.AccountId
import aktual.budget.model.AccountSpec.SpecificAccount
import aktual.budget.transactions.vm.TransactionsEvent.AccountReopened
import aktual.budget.transactions.vm.test.insertTransaction
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest

internal class ReopenAccountTest : TransactionsViewModelTestBase() {
  @Test
  fun `Reopening a closed account can be undone after the screen has gone`() = runTest {
    // given
    buildViewModel(SpecificAccount(ID))
    transactions.insertTransaction(id = "x", account = "a", category = "a", payee = "a")
    accountWriter.close(ID, transferTo = AccountId("b"))
    awaitUntil { isShownClosed() }
    lateinit var reopened: AccountReopened

    // when
    viewModel.events.test {
      viewModel.reopenAccount()
      val event = awaitItem()
      assertThat(event).isInstanceOf<AccountReopened>()
      reopened = event as AccountReopened
    }

    // then
    assertThat(reopened.name).isEqualTo("Amex")
    assertThat(accounts[ID]?.closed).isEqualTo(false)
    awaitUntil { !isShownClosed() }

    // when
    viewModel.viewModelScope.cancel()
    viewModel.undoAccountChange(reopened.undo)

    // then
    awaitUntil { accounts[ID]?.closed == true }
  }

  private fun isShownClosed(): Boolean {
    val loaded = viewModel.loadedAccount.value as? LoadedAccount.SpecificAccount
    return loaded?.account?.closed == true
  }

  private companion object {
    val ID = AccountId("a")
  }
}

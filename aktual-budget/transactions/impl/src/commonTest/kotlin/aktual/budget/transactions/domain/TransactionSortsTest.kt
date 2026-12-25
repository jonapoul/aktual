package aktual.budget.transactions.domain

import aktual.budget.model.AccountId
import aktual.budget.model.AccountSpec
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsSpec
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

internal class TransactionSortsTest {
  private val sorts = TransactionSortsImpl()

  @Test
  fun `Each list keeps its own sort`() = runTest {
    val payee = TransactionSort(Payee)

    sorts.observe(ACCOUNT).test {
      assertThat(awaitItem()).isEqualTo(Default)

      sorts.set(EVERY_ACCOUNT, TransactionSort(Notes))
      expectNoEvents()

      sorts.set(ACCOUNT, payee)
      assertThat(awaitItem()).isEqualTo(payee)
    }
    sorts.observe(ACCOUNT).test { assertThat(awaitItem()).isEqualTo(payee) }
  }

  private companion object {
    val EVERY_ACCOUNT = TransactionsSpec()
    val ACCOUNT = TransactionsSpec(AccountSpec.SpecificAccount(AccountId("a")))
  }
}

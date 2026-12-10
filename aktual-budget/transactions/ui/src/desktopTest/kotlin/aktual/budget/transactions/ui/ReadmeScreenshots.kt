package aktual.budget.transactions.ui

import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.transactions.vm.Transaction
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.Demo.Categories
import aktual.test.readme.Demo.Payees
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import androidx.compose.ui.test.onAllNodesWithText
import kotlin.test.Test
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus

class ReadmeScreenshots {
  @Test
  fun transactions() =
    readmeScreenshot(
      "feature_transactions",
      budgetName = Demo.BUDGET_NAME,
      colors = DarkColors,
      // Paging hands the rows over on the Main dispatcher, after the first frame
      interact = {
        waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
          onAllNodesWithText(Payees.MOVIES).fetchSemanticsNodes().isNotEmpty()
        }
      },
    ) {
      TransactionsScaffold(
        pagingData = previewPagingData(TRANSACTIONS),
        loadedAccount = AllAccounts,
        density = Comfortable,
        balance = Amount(5_312.70),
        isRoot = true,
        onAction = {},
      )
    }

  private companion object {
    const val LOAD_TIMEOUT_MS = 5_000L

    private data class Row(
      val daysAgo: Int,
      val account: String,
      val payee: String,
      val category: String,
      val amount: Double,
    )

    val TRANSACTIONS =
      listOf(
          Row(0, Accounts.BANK_OF_AMERICA, Payees.KROGER, Categories.FOOD, -64.27),
          Row(0, Accounts.CAPITAL_ONE, Payees.MOVIES, Categories.ENTERTAINMENT, -24.50),
          Row(1, Accounts.BANK_OF_AMERICA, Payees.FAST_INTERNET, Categories.INTERNET, -60.00),
          Row(2, Accounts.BANK_OF_AMERICA, Payees.DEPOSIT, Categories.INCOME, 1_850.00),
          Row(2, Accounts.HSBC, Payees.HOME_DEPOT, Categories.GENERAL, -132.18),
          Row(3, Accounts.CAPITAL_ONE, Payees.PUBLIX, Categories.FOOD, -41.06),
          Row(4, Accounts.BANK_OF_AMERICA, Payees.T_MOBILE, Categories.CELL, -75.00),
          Row(5, Accounts.HSBC, Payees.ONLINE_STORE, Categories.CLOTHING, -58.99),
          Row(6, Accounts.BANK_OF_AMERICA, Payees.DOMINION_POWER, Categories.POWER, -100.00),
          Row(7, Accounts.CAPITAL_ONE, Payees.KROGER, Categories.FOOD, -38.42),
        )
        .runningBalances(start = 5_312.70)
        .toImmutableList()

    // Newest first, so each row's balance is the one after it plus its amount
    private fun List<Row>.runningBalances(start: Double): List<Transaction> {
      var balance = start
      return mapIndexed { index, row ->
        val transaction =
          Transaction(
            id = TransactionId("demo-$index"),
            date = Demo.Today.minus(DatePeriod(days = row.daysAgo)),
            account = row.account,
            payee = row.payee,
            notes = null,
            category = row.category,
            amount = Amount(row.amount),
            balance = Amount(balance),
          )
        balance -= row.amount
        transaction
      }
    }
  }
}

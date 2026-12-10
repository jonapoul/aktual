package aktual.budget.payees.ui.list

import aktual.budget.model.PayeeId
import aktual.budget.payees.vm.list.PayeeItem
import aktual.budget.payees.vm.list.Success
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.Demo.Payees
import aktual.test.readme.readmeScreenshot
import aktual.theme.LightColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class ReadmeScreenshots {
  @Test
  fun payees() =
    readmeScreenshot("feature_payees", budgetName = Demo.BUDGET_NAME, colors = LightColors) {
      ListPayeesScaffold(state = Success(PAYEES), onAction = {})
    }

  private companion object {
    fun payee(
      name: String,
      transactions: Int,
      rules: Int = 0,
      isTransfer: Boolean = false,
      isFavorite: Boolean = false,
    ) =
      PayeeItem(
        id = PayeeId(name),
        name = name,
        isTransfer = isTransfer,
        isFavorite = isFavorite,
        learnsCategories = true,
        numTransactions = transactions,
        numRules = rules,
        isUnused = false,
      )

    val PAYEES =
      persistentListOf(
        payee(Accounts.ALLY_SAVINGS, transactions = 4, isTransfer = true),
        payee(Accounts.BANK_OF_AMERICA, transactions = 6, isTransfer = true),
        payee(Accounts.CAPITAL_ONE, transactions = 2, isTransfer = true),
        payee(Payees.DEPOSIT, transactions = 72, isFavorite = true),
        payee(Payees.DOMINION_POWER, transactions = 12, rules = 1),
        payee(Payees.EXTRA_WATERY, transactions = 12),
        payee(Payees.FAST_INTERNET, transactions = 12, rules = 1),
        payee(Payees.HOME_DEPOT, transactions = 48),
        payee(Payees.HOUSY_HOUSE, transactions = 12, rules = 1),
        payee(Payees.KROGER, transactions = 64, isFavorite = true),
        payee(Payees.MOVIES, transactions = 9),
        payee(Payees.ONLINE_STORE, transactions = 21),
        payee(Payees.PUBLIX, transactions = 37),
        payee(Payees.T_MOBILE, transactions = 12, rules = 1),
      )
  }
}

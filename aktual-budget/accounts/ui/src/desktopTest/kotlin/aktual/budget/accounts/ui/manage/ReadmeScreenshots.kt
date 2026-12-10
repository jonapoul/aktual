package aktual.budget.accounts.ui.manage

import aktual.budget.accounts.vm.manage.AccountSection
import aktual.budget.accounts.vm.manage.ManagedAccount
import aktual.budget.accounts.vm.manage.ManagedGroup
import aktual.budget.accounts.vm.manage.Success
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.sumOf
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.readmeScreenshot
import aktual.theme.LightColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

class ReadmeScreenshots {
  @Test
  fun accounts() =
    readmeScreenshot("feature_accounts", budgetName = Demo.BUDGET_NAME, colors = LightColors) {
      ManageAccountsScaffold(state = STATE, isRoot = true, onAction = {})
    }

  private companion object {
    val STATE =
      Success(
        onBudget =
          section(
            account(Accounts.BANK_OF_AMERICA, 4_317.24, 310),
            account(Accounts.ALLY_SAVINGS, 111.12, 19),
            account(Accounts.CAPITAL_ONE, 613.95, 41),
            account(Accounts.HSBC, 270.39, 36),
          ),
        offBudget =
          section(
            account(Accounts.VANGUARD, 3_024.61, 21, offBudget = true),
            account(Accounts.MORTGAGE, -317_051.80, 11, offBudget = true),
            account(Accounts.HOUSE_ASSET, 348_000.0, 5, offBudget = true),
            account(Accounts.ROTH_IRA, 2_727.55, 14, offBudget = true),
          ),
        groups = persistentListOf(),
        closed = persistentListOf(),
        closedExpanded = false,
      )

    fun account(name: String, balance: Double, transactions: Long, offBudget: Boolean = false) =
      ManagedAccount(
        id = AccountId(name),
        name = name,
        balance = Amount(balance),
        transactionCount = transactions,
        hasNotes = false,
        offBudget = offBudget,
        group = null,
      )

    fun section(vararg accounts: ManagedAccount): AccountSection {
      val total = accounts.toList().sumOf { it.balance }
      return AccountSection(
        total = total,
        groups =
          persistentListOf(ManagedGroup(null, "", total, accounts.toList().toPersistentList())),
      )
    }
  }
}

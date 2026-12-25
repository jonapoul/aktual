package aktual.budget.transactions.vm

import aktual.budget.accounts.domain.AccountWriter
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.SyncDao
import aktual.budget.db.dao.TagsDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.transactions.domain.TransactionSorter
import aktual.budget.transactions.vm.test.FakeBankSyncController
import aktual.budget.transactions.vm.test.FakeNewTransactions
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesTo

@ContributesTo(BudgetScope::class)
internal interface TestBudgetAccessors {
  val accounts: AccountDao
  val accountWriter: AccountWriter
  val transactions: TransactionDao
  val payees: PayeeDao
  val categories: CategoryDao
  val tags: TagsDao
  val sync: SyncDao
  val bankSync: FakeBankSyncController
  val newTransactions: FakeNewTransactions
  val sorter: TransactionSorter
}

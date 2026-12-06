package aktual.budget.transactions.vm

import aktual.budget.banksync.domain.BankSyncController
import aktual.budget.banksync.domain.BankSyncSummary
import aktual.budget.banksync.domain.NewTransactions
import aktual.budget.banksync.domain.canBankSync
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.AccountId
import aktual.budget.model.BudgetId
import aktual.core.model.BudgetServer
import aktual.core.utils.mapState
import aktual.core.utils.runCatchingCancellable
import aktual.log
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull

@Inject
internal class AccountBankSync(
  private val controller: BankSyncController,
  private val newTransactions: NewTransactions,
  private val transactionDao: TransactionDao,
  server: BudgetServer,
  budgetId: BudgetId,
) {
  val isAvailable: Boolean = server.canBankSync(budgetId)

  fun isSyncing(account: AccountId?): StateFlow<Boolean> =
    controller.progress.mapState { it.isRunning && account in it.pending }

  fun finished(account: AccountId?): Flow<BankSyncSummary> =
    controller.finished.mapNotNull { results ->
      BankSyncSummary.of(results.filter { it.account == account }, transactionDao::sortIds)
    }

  fun start(account: AccountId) {
    if (!controller.start(setOf(account))) log.d { "Bank sync already running" }
  }

  // The account's new transactions are seen while it's open, even ones a sync adds meanwhile
  suspend fun markSeenWhileOpen(account: AccountId) {
    newTransactions.counts
      .filter { account in it }
      .collect {
        runCatchingCancellable(
          attempt = { newTransactions.markSeen(account) },
          onFailure = { e -> log.w(e) { "Failed marking $account seen" } },
        )
      }
  }
}

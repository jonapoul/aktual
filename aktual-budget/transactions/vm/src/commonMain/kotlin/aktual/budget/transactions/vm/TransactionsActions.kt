package aktual.budget.transactions.vm

import aktual.budget.banksync.domain.AccountDeleter
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.transactions.domain.Reconciler
import aktual.budget.transactions.domain.TransactionWriter
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Instant

@Inject
internal class TransactionsActions(
  private val deleter: AccountDeleter,
  private val writer: TransactionWriter,
  private val reconciler: Reconciler,
  private val clock: Clock,
) {
  // Returns whether the bank login went with it
  suspend fun deleteAccount(account: AccountId): Boolean = deleter.delete(account)

  // A split parent takes its parts with it, and a transfer its other side, as in the editor
  suspend fun deleteTransaction(id: TransactionId) {
    writer.write(runTransfers = true) { delete(id) }
  }

  suspend fun setCleared(id: TransactionId, cleared: Boolean) = reconciler.setCleared(id, cleared)

  suspend fun unlock(id: TransactionId) = reconciler.unlock(id)

  suspend fun createAdjustment(account: AccountId, difference: Amount, notes: String) =
    reconciler.createAdjustment(account, difference, notes)

  // Returns when the account was reconciled
  suspend fun finishReconciling(account: AccountId, target: Amount): Instant {
    reconciler.finish(account, target)
    return clock.now()
  }
}

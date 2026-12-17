package aktual.budget.transactions.domain

import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.DatabaseTables.TRANSACTIONS
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.LocalChange
import aktual.budget.model.TransactionId
import aktual.budget.model.localChange
import aktual.budget.rules.domain.CategoryLearner
import aktual.budget.utils.BudgetSync
import aktual.core.utils.UuidGenerator
import aktual.di.BudgetScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Inject
@SingleIn(BudgetScope::class)
@ContributesBinding(BudgetScope::class)
class TransactionWriterImpl(
  private val budgetSync: BudgetSync,
  private val accountDao: AccountDao,
  private val categoryDao: CategoryDao,
  private val payeeDao: PayeeDao,
  private val transactionDao: TransactionDao,
  private val categoryLearner: CategoryLearner,
  private val uuidGenerator: UuidGenerator,
  private val clock: Clock,
) : TransactionWriter {
  private val mutex = Mutex()

  override suspend fun <R> write(
    runTransfers: Boolean,
    syncTransferDates: Boolean,
    learnCategories: Boolean,
    block: suspend TransactionBatch.() -> R,
  ): R = mutex.withLock {
    val batch = newBatch()
    val result = batch.block()
    send(batch)
    if (runTransfers) send(transfersOf(batch, syncTransferDates))
    if (learnCategories) categoryLearner.learn(batch.categorised())
    result
  }

  override suspend fun delete(id: TransactionId): TransactionUndo = mutex.withLock {
    val batch = newBatch()
    batch.delete(id)
    val undo = previousValues(batch.changes())
    send(batch)

    val transfers = transfersOf(batch)
    val undoTransfers = previousValues(transfers.changes())
    send(transfers)

    log.i { "Deleted transaction $id" }
    // If both batches changed a value, the first one has the original
    TransactionUndo((undo + undoTransfers).distinctBy { it.row to it.column })
  }

  override suspend fun undo(undo: TransactionUndo) = write { add(undo.changes) }

  // What the database has now for each value a delete is about to change
  private suspend fun previousValues(changes: List<LocalChange>): List<LocalChange> =
    changes.map { [dataset, row, column] ->
      check(dataset == TRANSACTIONS) { "Can't undo a change to $dataset" }
      val stored = checkNotNull(transactionDao.row(TransactionId(row))) { "No transaction $row" }
      when (column) {
        "tombstone" -> localChange(TRANSACTIONS, row, column, stored.tombstone == true)
        "transferred_id" -> localChange(TRANSACTIONS, row, column, stored.transferred_id?.value)
        "description" -> localChange(TRANSACTIONS, row, column, stored.description?.value)
        else -> error("Can't undo a change to $column")
      }
    }

  // The changes needed for the other side of each transfer in a batch that's been sent
  private suspend fun transfersOf(
    batch: TransactionBatchImpl,
    syncDates: Boolean = false,
  ): TransactionBatchImpl {
    val transfers = newBatch()
    Transfers(transfers, accountDao, payeeDao, transactionDao, syncDates).run(batch.touched())
    return transfers
  }

  private fun newBatch() =
    TransactionBatchImpl(
      accountDao = accountDao,
      categoryDao = categoryDao,
      payeeDao = payeeDao,
      transactionDao = transactionDao,
      uuidGenerator = uuidGenerator,
      clock = clock,
    )

  private suspend fun send(batch: TransactionBatchImpl) {
    val changes = batch.changes()
    if (changes.isEmpty()) return
    budgetSync(changes)
    log.i { "Wrote ${changes.size} transaction changes" }
  }
}

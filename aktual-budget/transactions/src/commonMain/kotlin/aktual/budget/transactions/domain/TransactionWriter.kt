package aktual.budget.transactions.domain

import aktual.budget.model.LocalChange
import aktual.budget.model.TransactionId
import kotlin.jvm.JvmInline

/**
 * Writes transactions, payees and accounts, like the db.insertTransaction() / updateTransaction() /
 * deleteTransaction() / insertPayee() / update('accounts') calls that
 * packages/loot-core/src/server/transactions/index.ts batchUpdateTransactions() and the bank sync
 * in accounts/sync.ts make inside batchMessages(). Everything goes through BudgetSync, which also
 * applies the changes to the local database.
 *
 * Rules aren't run, and transfers and category learning only when asked for.
 */
interface TransactionWriter {
  /**
   * Runs [block] to collect changes, then sends them all in one invoke() call, unless there are
   * none. Returns whatever [block] returns, e.g. the IDs it created. Calls run one at a time, so
   * each batch sees what the last one wrote. Don't call it again from inside [block].
   *
   * [runTransfers] is batchUpdateTransactions()'s flag of that name: once the changes are written,
   * the other side of every transfer among them is added, updated or removed to match, in a second
   * invoke() call. Bank sync leaves it off, as upstream's does.
   *
   * [syncTransferDates] also moves the other side of each transfer to its new date, as upstream's
   * sync-transfer-date pref does when a date is edited. If that side is a part of a split, the
   * split and all its parts move too. Only used with [runTransfers].
   *
   * [learnCategories] is the flag of that name too: afterwards, [CategoryLearner] looks at the
   * transactions that were added or given a category. Only user edits turn it on.
   */
  suspend fun <R> write(
    runTransfers: Boolean = false,
    syncTransferDates: Boolean = false,
    learnCategories: Boolean = false,
    block: suspend TransactionBatch.() -> R,
  ): R

  /**
   * Deletes a transaction as [write] would with runTransfers on. A split parent takes its parts
   * with it, and a transfer its other side.
   */
  suspend fun delete(id: TransactionId): TransactionUndo

  // Writes back the values the undone change replaced, in one batch
  suspend fun undo(undo: TransactionUndo)
}

// The values a change replaced, for [TransactionWriter.undo]
@JvmInline value class TransactionUndo(val changes: List<LocalChange>)

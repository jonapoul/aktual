package aktual.budget.transactions.vm.edit

import aktual.budget.model.AccountId
import aktual.budget.model.PayeeId
import aktual.budget.model.TransactionId
import aktual.budget.tags.domain.TagCreator
import aktual.budget.transactions.domain.LastTransaction
import aktual.budget.transactions.domain.NewTransaction
import aktual.budget.transactions.domain.TransactionBatch
import aktual.budget.transactions.domain.TransactionDraft
import aktual.budget.transactions.domain.TransactionWriter
import aktual.budget.transactions.domain.toNewTransaction
import aktual.budget.transactions.domain.transactionDiff
import dev.zacsweers.metro.Inject

// newPayees are the payees added by name, which are created as the transaction's saved
@Inject
internal class TransactionSaver(
  private val writer: TransactionWriter,
  private val lastTransaction: LastTransaction,
  private val tagCreator: TagCreator,
) {
  // Returns what was written, with the new payees' saved IDs
  suspend fun saveEdits(
    id: TransactionId,
    saved: TransactionDraft,
    draft: TransactionDraft,
    newPayees: Map<PayeeId, String>,
    syncTransferDates: Boolean,
  ): TransactionDraft {
    var written = draft
    writer.write(
      runTransfers = true,
      syncTransferDates = syncTransferDates,
      learnCategories = true,
    ) {
      written = withSavedPayees(draft, newPayees)
      transactionDiff(id, saved, written)?.let { write(it) }
    }
    return written
  }

  // Returns the payee it was saved with
  suspend fun saveNew(
    account: AccountId,
    draft: TransactionDraft,
    newPayees: Map<PayeeId, String>,
  ): PayeeId? {
    var savedPayee: PayeeId? = null
    writer.write(runTransfers = true, learnCategories = true) {
      val toSave = withSavedPayees(draft, newPayees)
      val fields = toSave.fields
      val transaction =
        NewTransaction(
          account = account,
          date = fields.date,
          amount = fields.amount,
          payee = fields.payee,
          category = fields.category,
          notes = fields.notes?.ifEmpty { null },
          cleared = fields.cleared,
          isParent = toSave.isSplit,
          schedule = fields.schedule,
        )
      val id = insert(transaction)
      toSave.parts.forEach { insert(it.toNewTransaction(id, account, fields)) }
      savedPayee = fields.payee
    }
    lastTransaction.set(draft.fields)
    return savedPayee
  }

  // A split parent takes its parts with it, and a transfer its other side
  suspend fun delete(id: TransactionId) {
    writer.write(runTransfers = true) { delete(id) }
  }

  // As upstream, the tag's created straight away rather than when the transaction's saved
  suspend fun createTag(tag: String) = tagCreator.create(tag)

  private suspend fun TransactionBatch.withSavedPayees(
    draft: TransactionDraft,
    newPayees: Map<PayeeId, String>,
  ): TransactionDraft =
    draft.copy(
      fields = draft.fields.copy(payee = savedPayee(draft.fields.payee, newPayees)),
      parts = draft.parts.map { it.copy(payee = savedPayee(it.payee, newPayees)) },
    )

  // Creates the payee if it's one of the new ones, unless one with its name has turned up since
  private suspend fun TransactionBatch.savedPayee(
    id: PayeeId?,
    newPayees: Map<PayeeId, String>,
  ): PayeeId? {
    val name = id?.let(newPayees::get) ?: return id
    return createPayee(name)
  }
}

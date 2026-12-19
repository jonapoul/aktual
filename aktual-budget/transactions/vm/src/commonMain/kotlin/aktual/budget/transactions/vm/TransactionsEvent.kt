package aktual.budget.transactions.vm

import aktual.budget.transactions.domain.TransactionUndo
import androidx.compose.runtime.Immutable

@Immutable
sealed interface TransactionsEvent {
  value object AccountDeleted : TransactionsEvent

  // Deleted, but its GoCardless bank login couldn't be removed from the server
  value object AccountDeletedBankLoginKept : TransactionsEvent

  value object DeleteAccountFailed : TransactionsEvent

  @JvmInline value class TransactionDeleted(val undo: TransactionUndo) : TransactionsEvent

  value object DeleteTransactionFailed : TransactionsEvent

  value object RestoreTransactionFailed : TransactionsEvent

  value object ReconcileFailed : TransactionsEvent

  @JvmInline value class FilterNameTaken(val name: String) : TransactionsEvent

  // Another saved filter, named [name], already has the same conditions
  @JvmInline value class FilterConditionsTaken(val name: String) : TransactionsEvent

  value object SaveFilterFailed : TransactionsEvent
}

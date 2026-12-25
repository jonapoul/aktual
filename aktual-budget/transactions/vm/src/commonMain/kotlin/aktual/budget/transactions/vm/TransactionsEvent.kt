package aktual.budget.transactions.vm

import aktual.budget.accounts.domain.AccountUndo
import aktual.budget.transactions.domain.TransactionUndo
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable
sealed interface TransactionsEvent {
  data object AccountDeleted : TransactionsEvent

  // Deleted, but its GoCardless bank login couldn't be removed from the server
  data object AccountDeletedBankLoginKept : TransactionsEvent

  data object DeleteAccountFailed : TransactionsEvent

  data class AccountReopened(val name: String, val undo: AccountUndo) : TransactionsEvent

  // Couldn't reopen the account, or undo closing or reopening it
  data object AccountChangeFailed : TransactionsEvent

  @JvmInline value class TransactionDeleted(val undo: TransactionUndo) : TransactionsEvent

  data object DeleteTransactionFailed : TransactionsEvent

  data object RestoreTransactionFailed : TransactionsEvent

  data object ReconcileFailed : TransactionsEvent

  @JvmInline value class FilterNameTaken(val name: String) : TransactionsEvent

  // Another saved filter, named [name], already has the same conditions
  @JvmInline value class FilterConditionsTaken(val name: String) : TransactionsEvent

  data object SaveFilterFailed : TransactionsEvent
}

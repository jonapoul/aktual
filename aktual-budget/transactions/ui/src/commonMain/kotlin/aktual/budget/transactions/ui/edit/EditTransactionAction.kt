package aktual.budget.transactions.ui.edit

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.PayeeId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate

@Immutable internal sealed interface EditTransactionAction

internal value object NavigateBack : EditTransactionAction

// Throws away any changes and closes
internal value object DiscardChanges : EditTransactionAction

// Puts a saved transaction back to what's saved
internal value object RevertChanges : EditTransactionAction

internal value object SaveTransaction : EditTransactionAction

internal value object DeleteTransaction : EditTransactionAction

internal value object UnlockReconciled : EditTransactionAction

internal value object DismissError : EditTransactionAction

internal value object CommitAmount : EditTransactionAction

internal value object GoToBudget : EditTransactionAction

internal value object ToggleHiddenCategories : EditTransactionAction

internal value class PickingCategory(val isPicking: Boolean) : EditTransactionAction

@JvmInline internal value class SetSyncTransferDate(val enabled: Boolean) : EditTransactionAction

internal value object FindNearbyPayees : EditTransactionAction

internal value object SavePayeeLocation : EditTransactionAction

// What changes one of the transaction's own fields
@Immutable internal sealed interface FieldAction : EditTransactionAction

@JvmInline internal value class SetAmount(val amount: Amount) : FieldAction

@JvmInline internal value class SetPayee(val id: PayeeId?) : FieldAction

@JvmInline internal value class CreatePayee(val name: String) : FieldAction

@JvmInline internal value class SetCategory(val id: CategoryId?) : FieldAction

@JvmInline internal value class SetAccount(val id: AccountId) : FieldAction

@JvmInline internal value class SetDate(val date: LocalDate) : FieldAction

@JvmInline internal value class SetNotes(val notes: String) : FieldAction

@JvmInline internal value class SetCleared(val cleared: Boolean) : FieldAction

@JvmInline internal value class CreateTag(val tag: String) : FieldAction

@JvmInline internal value class SetSchedule(val id: ScheduleId?) : FieldAction

// What changes a split and its parts
@Immutable internal sealed interface SplitAction : EditTransactionAction

internal value object SplitTransaction : SplitAction

internal value object AddSplit : SplitAction

@JvmInline internal value class RemoveSplit(val id: TransactionId) : SplitAction

@JvmInline internal value class FillRemaining(val id: TransactionId) : SplitAction

internal value class SetPartAmount(val id: TransactionId, val amount: Amount) : SplitAction

internal value class SetPartPayee(val id: TransactionId, val payee: PayeeId?) : SplitAction

internal value class CreatePartPayee(val id: TransactionId, val name: String) : SplitAction

internal value class SetPartCategory(val id: TransactionId, val category: CategoryId?) : SplitAction

internal value class SetPartNotes(val id: TransactionId, val notes: String) : SplitAction

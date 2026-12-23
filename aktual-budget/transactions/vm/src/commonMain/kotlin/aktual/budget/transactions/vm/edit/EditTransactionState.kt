package aktual.budget.transactions.vm.edit

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.PayeeId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import aktual.budget.payees.domain.PayeeMerge
import aktual.budget.rules.domain.PayeeRename
import aktual.budget.schedules.domain.Schedule
import aktual.budget.tags.domain.TagLabel
import aktual.budget.transactions.domain.SplitPart
import aktual.budget.transactions.domain.TransactionFields
import aktual.budget.transactions.vm.Transaction
import aktual.core.model.Distance
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// What the editor opens: a saved transaction, or a new one starting in the account or category of
// the list it was added from
@Immutable
sealed interface EditTransactionTarget {
  data class Existing(val id: TransactionId) : EditTransactionTarget

  data class New(val account: AccountId? = null, val category: CategoryId? = null) :
    EditTransactionTarget
}

// A saved transaction is always open for editing, and a new one is being created
@Immutable
sealed interface TransactionEditMode {
  val form: TransactionForm

  data class Edit(override val form: TransactionForm) : TransactionEditMode

  data class Create(override val form: TransactionForm) : TransactionEditMode
}

@Immutable
data class TransactionForm(
  val draft: TransactionFields,
  val payeeName: String?,
  val categoryName: String?,
  val accountName: String?,
  // Null if it's not linked, or its schedule's gone
  val schedule: Schedule? = null,
  // Transactions in an off budget account have no category
  val isOffBudget: Boolean,
  // Nor do transfers to another on budget account
  val isTransfer: Boolean = false,
  val hasChanges: Boolean,
  val options: TransactionOptions,
  // Empty unless the transaction is split
  val parts: ImmutableList<SplitPartForm> = persistentListOf(),
  // What's left to assign while a split's parts don't add up to its amount
  val splitRemaining: Amount? = null,
  // What the payee's location button does. Null where there's no location to use
  val locationAction: LocationAction? = null,
  val isLocating: Boolean = false,
  // Whether a date edit also moves the other side of its transfers. Null unless it's a saved
  // transfer, or has a part that is
  val syncTransferDate: Boolean? = null,
  // The account's balances around the transaction as it's drafted. Null without an account, or
  // while they're worked out for a different account or date
  val balances: TransactionBalances? = null,
  // How far the draft's amount is from what's saved. Null for a new transaction
  val amountChange: Amount? = null,
) {
  val isSplit: Boolean
    get() = parts.isNotEmpty()
}

@Immutable
data class TransactionBalances(
  val before: Amount,
  val after: Amount,
  // Counts any later transactions up to today. Null if that's the same as after, or the transaction
  // is dated after today
  val today: Amount? = null,
)

@Immutable
data class SplitPartForm(
  val part: SplitPart,
  val payeeName: String?,
  val categoryName: String?,
  // A transfer to another on budget account, which has no category
  val isTransfer: Boolean = false,
)

// A transaction as its detail screen shows it, with a split's parts as its children
@Immutable
data class TransactionDetails(
  val transaction: Transaction,
  val cleared: Boolean,
  val reconciled: Boolean,
  // Whether it, or a part of it, is a transfer whose other side is reconciled
  val hasReconciledTransfer: Boolean = false,
)

@Immutable data class EntityOption<T : Any>(val id: T, val name: String)

@Immutable
data class CategoryOption(
  val id: CategoryId,
  val name: String,
  // Whether it, or its group, is hidden
  val isHidden: Boolean = false,
  // What's left in it in the transaction's month. As upstream, income categories have none
  val balance: Amount? = null,
)

// A null name holds the categories that have no group
@Immutable
data class CategoryGroupOptions(
  val name: String?,
  val categories: ImmutableList<CategoryOption>,
  val isHidden: Boolean = false,
  val id: CategoryGroupId? = null,
)

// What the category picker lists for a search: the categories whose name has it, under their
// groups. A group whose own name has it keeps all of its categories
fun ImmutableList<CategoryGroupOptions>.matching(
  query: String,
): ImmutableList<CategoryGroupOptions> {
  if (query.isEmpty()) return this
  return mapNotNull { group ->
    if (group.name?.contains(query, ignoreCase = true) == true) return@mapNotNull group
    val categories = group.categories.filter { it.name.contains(query, ignoreCase = true) }
    if (categories.isEmpty()) null else group.copy(categories = categories.toImmutableList())
  }
    .toImmutableList()
}

// As upstream's ScheduleLink, completed schedules are only offered once they're shown, unless it's
// linked to one already
internal fun TransactionOptions.withSchedules(
  schedules: List<Schedule>,
  linked: ScheduleId?,
): TransactionOptions {
  val [linkable, completed] = schedules.partition { !it.isCompleted || it.id == linked }
  return copy(
    schedules = linkable.toImmutableList(),
    completedSchedules = completed.toImmutableList(),
  )
}

// What the editor's pickers offer
@Immutable
data class TransactionOptions(
  // Without the suggested ones
  val payees: ImmutableList<EntityOption<PayeeId>>,
  // The payees that transfer to another account, named after it
  val transfers: ImmutableList<EntityOption<PayeeId>>,
  val categoryGroups: ImmutableList<CategoryGroupOptions>,
  // Without the closed ones
  val accounts: ImmutableList<EntityOption<AccountId>>,
  // The favourite payees then the most used ones, shown before the rest
  val suggestedPayees: ImmutableList<EntityOption<PayeeId>> = persistentListOf(),
  // What the notes can be tagged with, without the hidden ones
  val tags: ImmutableList<TagLabel> = persistentListOf(),
  // What it can be linked to, soonest first
  val schedules: ImmutableList<Schedule> = persistentListOf(),
  // Only listed once the picker shows them
  val closedAccounts: ImmutableList<EntityOption<AccountId>> = persistentListOf(),
  val completedSchedules: ImmutableList<Schedule> = persistentListOf(),
  // Hidden categories are only in categoryGroups while they're shown, as the budget's
  // budget.showHiddenCategories has it
  val hasHiddenCategories: Boolean = false,
  val showHiddenCategories: Boolean = false,
  // Payees saved near where the user last looked, nearest first
  val nearbyPayees: ImmutableList<NearbyPayeeOption> = persistentListOf(),
)

@Immutable data class NearbyPayeeOption(val id: PayeeId, val name: String, val distance: Distance)

enum class LocationAction {
  // With no payee, looks for the ones saved near here
  FindNearby,
  // Saves where the user is against the payee
  Save,
}

@Immutable
sealed interface EditTransactionState {
  data object Loading : EditTransactionState

  sealed interface Failure : EditTransactionState

  data object NotFound : Failure

  @JvmInline value class OtherFailure(val reason: String) : Failure

  // A new transaction needs an account to go in and, as upstream has it, a category to pick
  sealed interface Empty : EditTransactionState

  data object NoCategories : Empty

  data object NoAccounts : Empty

  data class Loaded(
    // Null for a new transaction
    val saved: TransactionDetails?,
    val mode: TransactionEditMode,
    val isWorking: Boolean = false,
    // Set while a draft is open on a saved transaction that's changed elsewhere since
    val changedElsewhere: ChangedElsewhere? = null,
  ) : EditTransactionState {
    // A split can't be saved until its parts add up, nor can a transaction that's gone
    val canSave: Boolean
      get() =
        !isWorking &&
          when (mode) {
            is Edit ->
              mode.form.hasChanges &&
                mode.form.splitRemaining == null &&
                changedElsewhere != Deleted
            is Create -> mode.form.draft.account != null && mode.form.splitRemaining == null
          }
  }
}

// How a saved transaction changed elsewhere, e.g. by a sync, while a draft of it was open. Fields
// the draft hasn't changed follow what's saved, so only a conflict is overwritten by saving
enum class ChangedElsewhere {
  // Something the draft changed was changed elsewhere too
  Conflicting,
  Deleted,
}

@Immutable
sealed interface EditTransactionError {
  @JvmInline value class Saving(val reason: String) : EditTransactionError

  @JvmInline value class Deleting(val reason: String) : EditTransactionError

  @JvmInline value class CreatingTag(val reason: String) : EditTransactionError
}

// Payees that a saved edit left without transactions, offered to merge into the one they were
// changed to. As upstream's merge-unused-payees modal
@Immutable
data class UnusedPayees(
  val payees: ImmutableList<EntityOption<PayeeId>>,
  val target: EntityOption<PayeeId>,
)

// Each of these closes the screen
sealed interface EditTransactionEvent {
  data object Deleted : EditTransactionEvent

  data object Saved : EditTransactionEvent

  // Saved, after merging the payees it left unused. Holds what undoMerge() needs
  data class MergedPayees(
    val payees: UnusedPayees,
    val merge: PayeeMerge,
    val rename: PayeeRename?,
  ) : EditTransactionEvent

  // Saved, but merging the payees it left unused failed
  data object MergePayeesFailed : EditTransactionEvent

  data object Discarded : EditTransactionEvent

  sealed interface LocationEvent : EditTransactionEvent

  data object NearbyPayeesFound : LocationEvent

  data object NoNearbyPayees : LocationEvent

  data object LocationUnavailable : LocationEvent

  @JvmInline value class LocationSaved(val payee: String) : LocationEvent

  @JvmInline value class LocationAlreadySaved(val payee: String) : LocationEvent

  data object LocationSaveFailed : LocationEvent
}

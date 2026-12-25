package aktual.budget.transactions.ui

import aktual.budget.model.SortDirection
import aktual.budget.model.TransactionSort
import aktual.budget.transactions.domain.TransactionSection
import aktual.core.l10n.Strings
import aktual.core.ui.OnAction
import aktual.core.ui.SortSheet
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun TransactionSortSheet(
  sort: TransactionSort,
  fields: ImmutableList<TransactionSort.Field>,
  listState: LazyListState,
  onAction: OnAction<Action>,
  onDismiss: () -> Unit,
) =
  SortSheet(
    fields = fields,
    field = sort.field,
    direction = sort.direction,
    fieldLabel = { it.label() },
    onChange = { field, direction ->
      // Otherwise the list follows its top row to wherever that lands in the new order
      listState.requestScrollToItem(0)
      onAction(Action.SetSort(sort.with(field, direction)))
    },
    onDismiss = onDismiss,
    directions = remember(sort.field) { sort.field.directions() },
    directionLabel = { sort.field.directionLabel(it) },
  )

// A newly picked field starts in its own usual direction, not the last field's
private fun TransactionSort.with(field: TransactionSort.Field, direction: SortDirection) =
  if (field == this.field) copy(direction = direction) else TransactionSort(field)

// The usual direction first
private fun TransactionSort.Field.directions(): ImmutableList<SortDirection> =
  when (defaultDirection) {
    Ascending -> persistentListOf(Ascending, Descending)
    Descending -> persistentListOf(Descending, Ascending)
  }

// The order on its own, if that says which field it's for
@Composable
internal fun TransactionSort.label(): String {
  val order = field.directionLabel(direction)
  return when (field) {
    Account,
    Payee,
    Notes,
    Category -> Strings.transactionsSortNamed(field.label(), order)
    Date,
    Amount,
    Cleared -> order
  }
}

@Composable
private fun TransactionSort.Field.label(): String =
  when (this) {
    Date -> Strings.commonDate
    Account -> Strings.commonAccount
    Payee -> Strings.commonPayee
    Notes -> Strings.commonNotes
    Category -> Strings.commonCategory
    Amount -> Strings.commonAmount
    Cleared -> Strings.commonCleared
  }

@Composable
private fun TransactionSort.Field.directionLabel(direction: SortDirection): String {
  val ascending = direction == Ascending
  return when (this) {
    Date -> if (ascending) Strings.transactionsSortOldest else Strings.transactionsSortNewest
    Account,
    Payee,
    Notes,
    Category -> if (ascending) Strings.transactionsSortAToZ else Strings.transactionsSortZToA
    Amount -> if (ascending) Strings.transactionsSortSpending else Strings.transactionsSortIncome
    Cleared ->
      if (ascending) Strings.transactionsSortUncleared else Strings.transactionsSortReconciled
  }
}

@Composable
internal fun TransactionSection.label(field: TransactionSort.Field): String =
  when (this) {
    is Year -> year.toString()
    is Named -> name ?: field.missingLabel()
    is Noted ->
      if (hasNotes) Strings.transactionsSectionNotes else Strings.transactionsSectionNoNotes
    is Money -> if (isSpending) Strings.commonSpending else Strings.commonIncome
    is Status ->
      when (status) {
        Uncleared -> Strings.transactionsHeaderUncleared
        Cleared -> Strings.commonCleared
        Reconciled -> Strings.transactionReconciled
      }
  }

@Composable
private fun TransactionSort.Field.missingLabel(): String =
  when (this) {
    Payee -> Strings.commonNoPayee
    Category -> Strings.transactionsSectionNoCategory
    Date,
    Account,
    Notes,
    Amount,
    Cleared -> Strings.commonNone
  }

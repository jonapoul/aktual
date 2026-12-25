package aktual.budget.transactions.ui

import aktual.budget.model.SortDirection
import aktual.budget.model.TransactionSort
import aktual.budget.transactions.domain.TransactionSection
import aktual.core.l10n.Strings
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualSelectableDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.OnAction
import aktual.core.ui.SortSheet
import aktual.core.ui.isCompactWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val MenuWidth = 200.dp

// The pinned bar with its options: a sheet on a phone, or a menu where there's room to keep the
// list in view
@Composable
internal fun SortControl(
  section: SectionSummary?,
  sort: TransactionSort,
  fields: ImmutableList<TransactionSort.Field>,
  listState: LazyListState,
  onAction: OnAction<Action>,
) {
  var isOpen by remember { mutableStateOf(false) }
  val isCompact = isCompactWidth()
  val onChange = { newSort: TransactionSort -> changeSort(newSort, listState, onAction) }

  SortBar(
    summary = section,
    sort = sort,
    onClickSort = { isOpen = true },
    menu = {
      TransactionSortMenu(
        isOpen = isOpen && !isCompact,
        sort = sort,
        fields = fields,
        onChange = onChange,
        onDismiss = { isOpen = false },
      )
    },
  )

  if (isOpen && isCompact) {
    TransactionSortSheet(sort, fields, onChange, onDismiss = { isOpen = false })
  }
}

internal fun changeSort(
  sort: TransactionSort,
  listState: LazyListState,
  onAction: OnAction<Action>,
) {
  // Otherwise the list follows its top row to wherever that lands in the new order
  listState.requestScrollToItem(0)
  onAction(Action.SetSort(sort))
}

@Composable
private fun TransactionSortSheet(
  sort: TransactionSort,
  fields: ImmutableList<TransactionSort.Field>,
  onChange: (TransactionSort) -> Unit,
  onDismiss: () -> Unit,
) =
  SortSheet(
    fields = fields,
    field = sort.field,
    direction = sort.direction,
    fieldLabel = { it.label() },
    onChange = { field, direction -> onChange(sort.with(field, direction)) },
    onDismiss = onDismiss,
    directions = remember(sort.field) { sort.field.directions() },
    directionLabel = { sort.field.directionLabel(it) },
  )

// Stays open like the sheet, so a field and its direction can be picked together
@Composable
private fun TransactionSortMenu(
  isOpen: Boolean,
  sort: TransactionSort,
  fields: ImmutableList<TransactionSort.Field>,
  onChange: (TransactionSort) -> Unit,
  onDismiss: () -> Unit,
) =
  AktualDropdownMenu(
    // Fixed, so it doesn't move as the direction labels change with the field
    modifier = Modifier.width(MenuWidth),
    expanded = isOpen,
    onDismissRequest = onDismiss,
  ) {
    fields.fastForEach { field ->
      AktualSelectableDropdownMenuItem(
        isSelected = field == sort.field,
        text = field.label(),
        onClick = { onChange(sort.with(field, sort.direction)) },
      )
    }

    HorizontalDivider(color = colors.menuBorder)

    sort.field.directions().fastForEach { direction ->
      AktualSelectableDropdownMenuItem(
        isSelected = direction == sort.direction,
        text = sort.field.directionLabel(direction),
        onClick = { onChange(sort.with(sort.field, direction)) },
      )
    }
  }

// A newly picked field starts in its own usual direction, not the last field's
private fun TransactionSort.with(field: TransactionSort.Field, direction: SortDirection) =
  if (field == this.field) copy(direction = direction) else TransactionSort(field)

// Picking the sorted column again turns its order around
internal fun TransactionSort.pickColumn(field: TransactionSort.Field): TransactionSort =
  if (field == this.field) {
    copy(direction = if (direction == Ascending) Descending else Ascending)
  } else {
    TransactionSort(field)
  }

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

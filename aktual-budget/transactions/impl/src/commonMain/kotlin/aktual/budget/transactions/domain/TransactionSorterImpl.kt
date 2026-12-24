package aktual.budget.transactions.domain

import aktual.budget.db.dao.TransactionDao
import aktual.budget.db.dao.TransactionSortRow
import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSort
import aktual.core.utils.CoroutineContexts
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext

@Inject
@ContributesBinding(BudgetScope::class)
class TransactionSorterImpl
internal constructor(
  private val transactionDao: TransactionDao,
  private val contexts: CoroutineContexts,
) : TransactionSorter {
  override suspend fun sort(matches: SearchMatches, sort: TransactionSort): SortedTransactions {
    val rows = transactionDao.getSortRows(matches.ids)
    val parts = transactionDao.getSortRows(matches.children.keys).groupBy { it.parent }
    val splitPayees = if (sort.field == Payee) splitPayees(rows) else emptyMap()

    return withContext(contexts.default) {
      val listed = rows.mapTo(mutableSetOf()) { it.id }
      val sections =
        rows
          .map { SortItem(it, sort.field, splitPayees) }
          .sortedBy(sort)
          .groupBy { it.section }
          .map { [section, items] ->
            SortedSection(
              section = section,
              ids = items.map { it.row.id },
              total = Amount(items.sumOf { it.row.countedAmount(parts, listed) }),
            )
          }
      SortedTransactions(sections)
    }
  }

  // A split has no payee of its own, so it sorts by the one its row shows
  private suspend fun splitPayees(rows: List<TransactionSortRow>): Map<TransactionId, String?> =
    transactionDao.childrenOf(rows.filter { it.isParent }.map { it.id }).mapValues { [_, children]
      ->
      displayPayee(children)?.payeeOrTransferAccount()
    }

  // Rows are in list order to begin with, and sorting keeps the order of any that tie
  private fun List<SortItem>.sortedBy(sort: TransactionSort): List<SortItem> =
    when (sort.field) {
      Date -> if (sort.direction == Descending) this else asReversed()
      Account,
      Payee,
      Notes,
      Category ->
        sortedWith(
          compareBy<SortItem> { it.text == null }
            .then(sort.direction.apply(compareBy(TextOrder) { it.text.orEmpty() })),
        )
      TransactionSort.Field.Amount -> sortedWith(sort.direction.apply(compareBy { it.row.amount }))
      Cleared -> sortedWith(sort.direction.apply(compareBy { it.row.status() }))
    }

  // Only the matching parts of a split count, and a part listed along with its parent doesn't
  private fun TransactionSortRow.countedAmount(
    parts: Map<TransactionId?, List<TransactionSortRow>>,
    listed: Set<TransactionId>,
  ): Long {
    val matching = parts[id]
    return when {
      matching != null -> matching.sumOf { it.amount }
      parent in listed -> 0L
      else -> amount
    }
  }
}

private class SortItem(
  val row: TransactionSortRow,
  field: TransactionSort.Field,
  splitPayees: Map<TransactionId, String?>,
) {
  // Null when blank, and for fields that aren't text
  val text: String? =
    when (field) {
      Account -> row.accountName
      Payee -> if (row.isParent) splitPayees[row.id] else row.transferAccountName ?: row.payeeName
      Notes -> row.notes
      Category -> row.categoryName
      Date,
      TransactionSort.Field.Amount,
      Cleared -> null
    }?.takeIf(String::isNotBlank)

  val section: TransactionSection =
    when (field) {
      Date -> TransactionSection.Year(row.date.year)
      Account,
      Payee,
      Category -> TransactionSection.Named(text)
      Notes -> TransactionSection.Noted(hasNotes = text != null)
      TransactionSort.Field.Amount -> TransactionSection.Money(isSpending = row.amount < 0)
      Cleared -> TransactionSection.Status(row.status())
    }
}

private fun TransactionSortRow.status(): ClearedStatus =
  when {
    reconciled -> Reconciled
    cleared -> Cleared
    else -> Uncleared
  }

// Names that only differ by case stay apart, so each keeps one section
private val TextOrder: Comparator<String> = String.CASE_INSENSITIVE_ORDER.then(naturalOrder())

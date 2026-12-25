package aktual.budget.transactions.domain

import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSort

// Puts a list's transactions in any order, by what its rows show. Lists in the default order can
// page straight from the database instead
interface TransactionSorter {
  // Blank values go last in both directions, and ties are newest first
  suspend fun sort(matches: SearchMatches, sort: TransactionSort): SortedTransactions
}

data class SortedTransactions(val sections: List<SortedSection>) {
  val ids: List<TransactionId> = sections.flatMap { it.ids }
}

// total only counts the matching parts of a split, as SearchMatches.counted
data class SortedSection(
  val section: TransactionSection,
  val ids: List<TransactionId>,
  val total: Amount,
)

// What the transactions of a section share
sealed interface TransactionSection {
  data class Year(val year: Int) : TransactionSection

  // An account, payee or category. Null for the transactions without one
  data class Named(val name: String?) : TransactionSection

  data class Noted(val hasNotes: Boolean) : TransactionSection

  data class Money(val isSpending: Boolean) : TransactionSection

  data class Status(val status: ClearedStatus) : TransactionSection
}

// In ascending order
enum class ClearedStatus {
  Uncleared,
  Cleared,
  Reconciled,
}

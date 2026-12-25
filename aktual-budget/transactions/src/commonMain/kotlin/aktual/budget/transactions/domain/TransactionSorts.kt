package aktual.budget.transactions.domain

import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsSpec
import kotlinx.coroutines.flow.StateFlow

// How each list is sorted. Kept until the budget closes, so a list opens as it was left, and never
// synced
interface TransactionSorts {
  fun observe(spec: TransactionsSpec): StateFlow<TransactionSort>

  fun set(spec: TransactionsSpec, sort: TransactionSort)
}

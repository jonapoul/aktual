package aktual.budget.transactions.domain

import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsSpec
import aktual.core.utils.mapState
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

@Inject
@SingleIn(BudgetScope::class)
@ContributesBinding(BudgetScope::class)
class TransactionSortsImpl internal constructor() : TransactionSorts {
  private val sorts =
    MutableStateFlow<PersistentMap<TransactionsSpec, TransactionSort>>(persistentMapOf())

  override fun observe(spec: TransactionsSpec): StateFlow<TransactionSort> = sorts.mapState {
    it[spec] ?: Default
  }

  override fun set(spec: TransactionsSpec, sort: TransactionSort) = sorts.update {
    it.putting(spec, sort)
  }
}

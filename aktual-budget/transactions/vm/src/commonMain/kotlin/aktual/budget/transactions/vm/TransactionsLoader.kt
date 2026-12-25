package aktual.budget.transactions.vm

import aktual.budget.db.dao.ClearedBalances
import aktual.budget.db.dao.TagsDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSpec
import aktual.budget.model.Amount
import aktual.budget.model.TransactionSearch
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsSpec
import aktual.budget.tags.domain.TagLabel
import aktual.budget.tags.domain.toTagLabels
import aktual.budget.transactions.domain.TransactionMatcher
import aktual.budget.transactions.domain.TransactionSorter
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Inject
internal class TransactionsLoader(
  private val transactionDao: TransactionDao,
  private val tagsDao: TagsDao,
  private val matcher: TransactionMatcher,
  private val sorter: TransactionSorter,
) {
  fun pagingSource(
    spec: TransactionsSpec,
    hideReconciled: Boolean,
    search: TransactionSearch?,
    sort: TransactionSort,
  ) =
    TransactionsPagingSource(
      transactionDao = transactionDao,
      tagsDao = tagsDao,
      matcher = matcher,
      sorter = sorter,
      spec = spec,
      hideReconciled = hideReconciled,
      search = search,
      sort = sort,
    )

  fun observeChanges(): Flow<Unit> = transactionDao.observeChanges()

  fun observeBalance(spec: AccountSpec): Flow<Amount> =
    when (spec) {
      AllAccounts -> transactionDao.observeBalance()
      is SpecificAccount -> transactionDao.observeBalance(spec.id)
      is Group -> transactionDao.observeBalance(spec.group)
    }.map(::Amount)

  // The sum of a narrowed list's transactions, or null for a whole account's list
  suspend fun total(
    spec: TransactionsSpec,
    hideReconciled: Boolean,
    search: TransactionSearch?,
  ): Amount? =
    TransactionListMatches(transactionDao, tagsDao, matcher, spec)
      .counted(search, hideReconciled)
      ?.let { ids -> Amount(transactionDao.sumAmounts(ids)) }

  fun observeClearedBalances(account: AccountId): Flow<ClearedBalances> =
    transactionDao.observeClearedBalances(account)

  fun observeTags(): Flow<ImmutableList<TagLabel>> =
    tagsDao.observeTags().map { rows -> rows.toTagLabels() }
}

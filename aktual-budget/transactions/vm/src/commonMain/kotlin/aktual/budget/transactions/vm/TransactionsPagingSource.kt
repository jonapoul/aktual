package aktual.budget.transactions.vm

import aktual.budget.db.dao.KnownBalance
import aktual.budget.db.dao.TagsDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.db.dao.TransactionRow
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSearch
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsSpec
import aktual.budget.transactions.domain.SearchMatches
import aktual.budget.transactions.domain.TransactionMatcher
import aktual.budget.transactions.domain.TransactionSorter
import aktual.core.utils.runSuspendCatching
import androidx.paging.PagingSource
import androidx.paging.PagingState

internal class TransactionsPagingSource(
  private val transactionDao: TransactionDao,
  tagsDao: TagsDao,
  matcher: TransactionMatcher,
  private val sorter: TransactionSorter,
  private val spec: TransactionsSpec,
  // Only applies to a single account's list
  private val hideReconciled: Boolean = false,
  // An active search, see TransactionsSpec.activeSearch
  private val search: TransactionSearch? = null,
  private val sort: TransactionSort = Default,
) : PagingSource<PageKey, Transaction>() {
  // A #tag match can't be expressed as a SQL offset query, so for tag-filtered specs we resolve the
  // full ordered id list once and page over it in memory. Cached for this source's lifetime - a new
  // source is created whenever the data is invalidated.
  private var filteredIds: SearchMatches? = null

  // The same for a report's drilled down list, whose conditions are matched in memory, a
  // schedule's linked transactions and a bank sync's new ones
  private var filterIds: List<TransactionId>? = null

  // And for a searched account list, matched in memory too
  private var searchIds: SearchMatches? = null

  // The whole list in any order but newest first, which pages straight from the database
  private var sortedList: SortedList? = null

  // How many rows an oldest first account list has, to page it backwards
  private var rowCount: Int? = null

  private val matches = TransactionListMatches(transactionDao, tagsDao, matcher, spec)

  // A whole account's list, which has a running balance in either date order
  private val isWholeList = spec.isAccountList && search == null

  private val accountId = (spec.accountSpec as? SpecificAccount)?.id

  override suspend fun load(params: LoadParams<PageKey>): LoadResult<PageKey, Transaction> =
    runSuspendCatching {
      loadTransactions(params)
    }
    .getOrElse { e -> LoadResult.Error(e) }

  private suspend fun loadTransactions(
    params: LoadParams<PageKey>,
  ): LoadResult<PageKey, Transaction> {
    // Keys are row offsets, not page numbers, since the first load is bigger than the rest. A
    // prepend's key is the offset its page ends at. A refresh can follow a change to the data, so
    // it works the balance out again rather than carrying it
    val key = params.key?.offset ?: 0
    val known = params.key?.balance.takeIf { params !is Refresh }
    val isPrepend = params is Prepend
    val start = if (isPrepend) (key - params.loadSize).coerceAtLeast(0) else key
    val size = if (isPrepend) key - start else params.loadSize
    val [transactions, top] = loadRows(start, size, known)

    // The balances at the newest and oldest rows. An oldest first list has them the other way up
    val newer = top?.let(KnownBalance::Below)
    val older = top?.let {
      KnownBalance.Top(it - transactions.sumOf { row -> row.amount.toLong() })
    }
    val isOldestFirst = sort.field == Date && sort.direction == Ascending
    val above = if (isOldestFirst) older else newer
    val below = if (isOldestFirst) newer else older
    return LoadResult.Page(
      data = transactions,
      prevKey = if (start > 0) PageKey(start, above) else null,
      nextKey = if (transactions.size < size) null else PageKey(start + transactions.size, below),
    )
  }

  private suspend fun loadRows(start: Int, size: Int, known: KnownBalance?): LoadedPage {
    val offset = start.toLong()
    val limit = size.toLong()
    val filtered = spec.filtered
    val tagSpec = spec.tagSpec
    return when {
      sort != Default ->
        if (isWholeList && sort.field == Date) {
          loadOldestFirst(start, size, known)
        } else {
          loadSorted(offset, limit)
        }

      // As category lists, a report's drilled down list has no balance and shows split parts
      filtered != null -> {
        val ids = filterIds ?: matches.filtered(filtered).also { filterIds = it }
        val rows = transactionDao.getByIds(ids.page(offset, limit))
        LoadedPage(rows.map { it.toTransaction(balance = null) })
      }

      search != null -> {
        val found = searchIds ?: matches.searched(search, hideReconciled).also { searchIds = it }
        loadMatches(found, offset, limit)
      }

      tagSpec is SpecificTag -> {
        val tagged = filteredIds ?: matches.tagged(tagSpec.id).also { filteredIds = it }
        loadMatches(tagged, offset, limit)
      }

      else -> loadPage(limit, offset, known)
    }
  }

  // A running balance means little over a subset of the account, so searches and tag lists have
  // none. They show splits with their matching parts
  private suspend fun loadMatches(found: SearchMatches, offset: Long, limit: Long): LoadedPage {
    val rows = transactionDao.getByIds(found.ids.page(offset, limit))
    val children = childrenOf(rows)
    return LoadedPage(
      rows.map { row ->
        row.toTransaction(
          balance = null,
          children = children[row.id].orEmpty(),
          shownChildren = found.children.keys,
        )
      },
    )
  }

  // Oldest first is the exact reverse of newest first, with the same balance after each row. So
  // this reverses the newest first page that ends as far from the end as this one starts from the
  // top
  private suspend fun loadOldestFirst(start: Int, size: Int, known: KnownBalance?): LoadedPage {
    val count = rowCount ?: matches.accountIds(hideReconciled).size.also { rowCount = it }
    val end = (count - start).coerceAtLeast(0)
    val from = (end - size).coerceAtLeast(0)
    if (from == end) return LoadedPage(emptyList())
    val page = loadPage(limit = (end - from).toLong(), offset = from.toLong(), known)
    return page.copy(transactions = page.transactions.asReversed())
  }

  // Neighbouring rows aren't neighbours in time, so these have no balance
  private suspend fun loadSorted(offset: Long, limit: Long): LoadedPage {
    val list = sortedList ?: sortList().also { sortedList = it }
    val rows = transactionDao.getByIds(list.ids.page(offset, limit))
    // Filtered lists show split parts as rows of their own
    val children = if (spec.filtered == null) childrenOf(rows) else emptyMap()
    val transactions = rows.map { row ->
      row
        .toTransaction(
          balance = null,
          children = children[row.id].orEmpty(),
          shownChildren = list.shownChildren,
        )
        .copy(section = list.sections[row.id])
    }
    return LoadedPage(transactions)
  }

  private suspend fun sortList(): SortedList {
    val listed = matches.listed(search, hideReconciled)
    val sorted = sorter.sort(listed, sort)
    val sections = buildMap {
      if (sort.field != Date) {
        sorted.sections.forEach { [section, ids, total] ->
          val rowSection = RowSection(section, ids.size, total)
          ids.forEach { put(it, rowSection) }
        }
      }
    }
    return SortedList(
      ids = sorted.ids,
      sections = sections,
      shownChildren = if (isWholeList) null else listed.children.keys,
    )
  }

  // A running balance means little over a subset of the account, so uncategorised lists have none
  private suspend fun loadPage(limit: Long, offset: Long, known: KnownBalance?): LoadedPage =
    when (val categorySpec = spec.categorySpec) {
      AllCategories -> {
        val page =
          when (val accountSpec = spec.accountSpec) {
            AllAccounts -> transactionDao.getPaged(limit, offset, known)
            is SpecificAccount ->
              transactionDao.getByAccountPaged(accountSpec.id, limit, offset, hideReconciled, known)
            is Group -> transactionDao.getByGroupPaged(accountSpec.group, limit, offset, known)
          }
        // With reconciled rows hidden, the rows between pages aren't all shown, so there's nothing
        // to carry
        LoadedPage(
          transactions = page.toTransactions(childrenOf(page.rows)),
          top = page.top.takeUnless { hideReconciled && spec.accountSpec is SpecificAccount },
        )
      }

      Uncategorised -> {
        val rows = transactionDao.getUncategorisedPaged(accountId, limit, offset)
        LoadedPage(rows.map { it.toTransaction(balance = null) })
      }

      // As uncategorised lists, a category's has no balance and shows split parts as rows
      is SpecificCategory -> {
        val rows =
          transactionDao.getByCategoryPaged(
            categorySpec.id,
            categorySpec.dates,
            accountId,
            limit,
            offset,
          )
        LoadedPage(rows.map { it.toTransaction(balance = null) })
      }
    }

  // top is the balance after the page's first row, when its list has a running balance
  private data class LoadedPage(val transactions: List<Transaction>, val top: Long? = null)

  // As TransactionRow.toTransaction, a null shownChildren shows every child
  private data class SortedList(
    val ids: List<TransactionId>,
    val sections: Map<TransactionId, RowSection>,
    val shownChildren: Set<TransactionId>?,
  )

  // One query for all of the page's splits, and none when it has no splits
  private suspend fun childrenOf(
    rows: List<TransactionRow>,
  ): Map<TransactionId, List<TransactionRow>> {
    val parents = rows.filter { it.isParent }.map { it.id }
    return if (parents.isEmpty()) emptyMap() else transactionDao.childrenOf(parents)
  }

  private fun List<TransactionId>.page(offset: Long, limit: Long): List<TransactionId> {
    val from = offset.toInt().coerceIn(0, size)
    val to = (from + limit.toInt()).coerceAtMost(size)
    return subList(from, to)
  }

  // Reload from the page nearest the scroll position, so a refresh keeps the user roughly in place
  override fun getRefreshKey(state: PagingState<PageKey, Transaction>): PageKey? =
    state.anchorPosition?.let { anchorPosition ->
      val anchorPage = state.closestPageToPosition(anchorPosition)
      anchorPage?.let { PageKey(it.prevKey?.offset ?: 0) }
    }
}

// The row offset a page starts at, or a prepend's ends at, with the balance its neighbour knows
internal data class PageKey(val offset: Int, val balance: KnownBalance? = null)

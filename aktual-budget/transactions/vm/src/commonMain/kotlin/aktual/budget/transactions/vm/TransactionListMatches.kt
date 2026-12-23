package aktual.budget.transactions.vm

import aktual.budget.db.dao.TagsDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.db.dao.TransactionNotes
import aktual.budget.model.FilteredSpec
import aktual.budget.model.TagId
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSearch
import aktual.budget.model.TransactionsSpec
import aktual.budget.model.notesContainTag
import aktual.budget.transactions.domain.SearchMatches
import aktual.budget.transactions.domain.TransactionMatcher

// Which transactions a list narrowed to part of its accounts holds, for its pages and its total
internal class TransactionListMatches(
  private val transactionDao: TransactionDao,
  private val tagsDao: TagsDao,
  private val matcher: TransactionMatcher,
  private val spec: TransactionsSpec,
) {
  private val accountId = (spec.accountSpec as? SpecificAccount)?.id

  // The transactions that add up to the list's total, or null for a whole account's list, which has
  // a balance instead
  suspend fun counted(
    search: TransactionSearch?,
    hideReconciled: Boolean,
  ): Collection<TransactionId>? {
    val filtered = spec.filtered
    val tagSpec = spec.tagSpec
    return when {
      filtered != null -> filtered(filtered)
      search != null -> searched(search, hideReconciled).counted
      tagSpec is SpecificTag -> tagged(tagSpec.id).counted
      else -> categorised()?.map { it.id }
    }
  }

  suspend fun searched(search: TransactionSearch, hideReconciled: Boolean): SearchMatches =
    matcher.search(spec.accountSpec, search, hideReconciled)

  suspend fun tagged(id: TagId): SearchMatches {
    val tagName = tagsDao.getTag(id)?.tag ?: return SearchMatches()
    // A split's children match its own notes too, as CompiledTransactionFilter does
    val matches = { row: TransactionNotes ->
      listOfNotNull(row.notes, row.parentNotes).any { notesContainTag(it, tagName) }
    }
    return when (val categorySpec = spec.categorySpec) {
      AllCategories -> {
        val rows =
          when (val accountSpec = spec.accountSpec) {
            AllAccounts -> transactionDao.getIdsAndNotes()
            is SpecificAccount -> transactionDao.getIdsAndNotesByAccount(accountSpec.id)
            is Group -> transactionDao.getIdsAndNotesByGroup(accountSpec.group)
          }
        groupSplits(rows, rows.filter(matches))
      }

      Uncategorised -> {
        val rows = transactionDao.getUncategorisedIdsAndNotes(accountId)
        SearchMatches(ids = rows.filter(matches).map { it.id })
      }

      is SpecificCategory -> {
        val rows =
          transactionDao.getIdsAndNotesByCategory(categorySpec.id, categorySpec.dates, accountId)
        SearchMatches(ids = rows.filter(matches).map { it.id })
      }
    }
  }

  suspend fun filtered(filtered: FilteredSpec): List<TransactionId> =
    when (filtered) {
      is Conditions -> matcher.matching(filtered.filter)
      is LinkedToSchedule -> transactionDao.getIdsBySchedule(filtered.id)
      is SpecificIds -> transactionDao.sortIds(filtered.ids)
    }

  private suspend fun categorised(): List<TransactionNotes>? =
    when (val categorySpec = spec.categorySpec) {
      AllCategories -> null
      Uncategorised -> transactionDao.getUncategorisedIdsAndNotes(accountId)
      is SpecificCategory ->
        transactionDao.getIdsAndNotesByCategory(categorySpec.id, categorySpec.dates, accountId)
    }

  // A split takes one slot, as its parent, if the parent or any of its children match
  private fun groupSplits(
    rows: List<TransactionNotes>,
    matching: List<TransactionNotes>,
  ): SearchMatches {
    val [topLevel, children] = matching.partition { it.parent == null }
    val parents = buildMap { children.forEach { row -> row.parent?.let { put(row.id, it) } } }
    val ids = topLevel.mapTo(mutableSetOf()) { it.id } + parents.values
    return SearchMatches(
      ids = rows.filter { it.parent == null && it.id in ids }.map { it.id },
      children = parents,
    )
  }
}

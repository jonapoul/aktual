package aktual.budget.tags.vm.list

import aktual.budget.db.dao.DatabaseTables.PREFERENCES
import aktual.budget.db.dao.DatabaseTables.TAGS
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.TagsDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.SyncedPrefKey.Global.ShowHiddenTags
import aktual.budget.model.TagId
import aktual.budget.model.TagSort
import aktual.budget.model.localChange
import aktual.budget.model.tagsInNotes
import aktual.budget.model.tombstone
import aktual.budget.model.untombstone
import aktual.budget.utils.BudgetSync
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.TagPreferences
import alakazam.kotlin.requireMessage
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class ListTagsViewModel
internal constructor(
  private val tagsDao: TagsDao,
  private val transactionDao: TransactionDao,
  preferencesDao: PreferencesDao,
  private val budgetSync: BudgetSync,
  private val preferences: TagPreferences,
  private val budgetScope: BudgetCoroutineScope,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  private val mutableQuery = MutableStateFlow("")
  val query: StateFlow<String> = mutableQuery

  private val mutableEvents =
    MutableSharedFlow<ListTagsEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<ListTagsEvent> = mutableEvents.asSharedFlow()

  // upstream's show-hidden-tags synced pref, off unless set to "true"
  val showHidden: StateFlow<Boolean> =
    preferencesDao
      .observe(ShowHiddenTags)
      .map { it == "true" }
      .catch { e ->
        log.e(e) { "Failed loading show-hidden-tags" }
        emit(false)
      }
      .stateIn(viewModelScope, Eagerly, initialValue = false)

  val state: StateFlow<ListTagsState> =
    retries
      .onStart { emit(Unit) }
      .flatMapLatest {
        combine(
            observeTags(),
            preferences.sortField.asFlow(),
            preferences.sortDirection.asFlow(),
            showHidden,
            mutableQuery,
          ) { tags, sortField, sortDirection, showHidden, query ->
            val visible = if (showHidden) tags else tags.filterNot { it.hidden }
            val trimmed = query.trim().removePrefix("#")
            if (visible.isEmpty()) {
              Empty
            } else {
              val matching = visible.filter { trimmed.isEmpty() || it.matches(trimmed) }
              buildSuccessState(matching, TagSort(sortField, sortDirection), trimmed)
            }
          }
          .onStart { emit(Loading) }
          .catch { e ->
            log.e(e) { "Failed loading tags" }
            emit(Failure(e.requireMessage()))
          }
      }
      .stateIn(viewModelScope, Eagerly, initialValue = Loading)

  fun setQuery(query: String) {
    mutableQuery.update { query }
  }

  fun retry() {
    retries.tryEmit(Unit)
  }

  // Recounts when transactions change too, since their notes hold the tag usages
  private fun observeTags(): Flow<List<TagItem>> =
    combine(tagsDao.observeTags(), transactionDao.observeChanges()) { rows, _ -> rows }
      .mapLatest { rows ->
        val counts = transactionCountsByTag()
        rows.mapNotNull { row -> row.toTagItem(counts[row.tag?.lowercase()] ?: 0) }
      }

  // Counts, per lowercased tag name, how many transactions reference that tag in their notes.
  // A single transaction counts once even if it mentions the tag multiple times.
  private suspend fun transactionCountsByTag(): Map<String, Int> {
    val counts = HashMap<String, Int>()
    for (notes in transactionDao.getNotesContainingHash()) {
      for (name in tagsInNotes(notes)) {
        counts[name] = (counts[name] ?: 0) + 1
      }
    }
    return counts
  }

  fun delete(id: TagId) {
    viewModelScope.launch {
      val item = (state.value as? Success)?.tags?.firstOrNull { it.id == id }
      runCatchingCancellable(
        attempt = {
          // applies the tombstone to the local db and queues it for sync
          budgetSync(tombstone(dataset = TAGS, row = id.toString()))
          if (item != null) {
            mutableEvents.tryEmit(ListTagsEvent.Deleted(item))
          }
          log.d { "Tombstoned tag $id" }
        },
        onFailure = { e ->
          log.e(e) { "Failed deleting tag $id" }
          mutableEvents.tryEmit(ListTagsEvent.DeleteFailed(item?.tag))
        },
      )
    }
  }

  // The undo snackbar can outlive this screen, so the restore can't be tied to viewModelScope
  fun undoDelete(item: TagItem) {
    budgetScope.launch {
      runCatchingCancellable(
        attempt = {
          // reverse the tombstone in the local db and queue the reversal for sync. The row's other
          // columns were never touched by the delete, so clearing the tombstone fully restores it
          budgetSync(untombstone(dataset = TAGS, row = item.id.toString()))
          log.d { "Restored tag ${item.id}" }
        },
        onFailure = { e ->
          log.e(e) { "Failed restoring tag ${item.id}" }
          mutableEvents.tryEmit(ListTagsEvent.RestoreFailed(item.tag))
        },
      )
    }
  }

  // Hiding emits an event so the screen can offer undo. Like undoDelete, this can be called from a
  // snackbar that outlives the screen, so it runs in the budget scope
  fun setHidden(item: TagItem, hidden: Boolean) {
    budgetScope.launch {
      runCatchingCancellable(
        attempt = {
          budgetSync(localChange(TAGS, item.id.toString(), "hidden", hidden))
          if (hidden) {
            mutableEvents.tryEmit(ListTagsEvent.Hidden(item))
          }
          log.d { "Set tag ${item.id} hidden=$hidden" }
        },
        onFailure = { e ->
          log.e(e) { "Failed setting tag ${item.id} hidden=$hidden" }
          mutableEvents.tryEmit(ListTagsEvent.VisibilityFailed(item.tag))
        },
      )
    }
  }

  fun setShowHidden(show: Boolean) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          budgetSync(localChange(PREFERENCES, ShowHiddenTags.key, "value", show.toString()))
        },
        onFailure = { e -> log.e(e) { "Failed setting show-hidden-tags=$show" } },
      )
    }
  }

  fun setSort(sort: TagSort) {
    viewModelScope.launch {
      preferences.sortField.set(sort.field)
      preferences.sortDirection.set(sort.direction)
    }
  }

  private fun buildSuccessState(tags: List<TagItem>, sort: TagSort, query: String) =
    Success(tags = tags.sortedWith(sort.comparator()).toImmutableList(), sort = sort, query = query)

  private fun TagItem.matches(query: String): Boolean =
    tag.contains(query, ignoreCase = true) || description.contains(query, ignoreCase = true)

  private fun TagSort.comparator(): Comparator<TagItem> {
    val byField =
      when (field) {
        Name -> compareBy { it.tag.lowercase() }
        Usage -> compareBy<TagItem> { it.numTransactions }.thenBy { it.tag.lowercase() }
      }
    return direction.apply(byField)
  }
}

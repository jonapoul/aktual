package aktual.budget.payees.vm.list

import aktual.budget.db.dao.DatabaseTables.PAYEES
import aktual.budget.model.localChange
import aktual.budget.model.tombstone
import aktual.budget.model.untombstone
import aktual.budget.payees.domain.PayeeMerger
import aktual.budget.payees.vm.PayeesLoader
import aktual.budget.rules.domain.CategoryLearningPref
import aktual.budget.utils.BudgetSync
import aktual.core.utils.requireMessage
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class ListPayeesViewModel
internal constructor(
  loader: PayeesLoader,
  private val budgetSync: BudgetSync,
  private val merger: PayeeMerger,
  private val learning: CategoryLearningPref,
  private val budgetScope: BudgetCoroutineScope,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  private val mutableEvents =
    MutableSharedFlow<ListPayeesEvent>(extraBufferCapacity = 1, onBufferOverflow = DROP_OLDEST)
  val events: SharedFlow<ListPayeesEvent> = mutableEvents.asSharedFlow()

  private val unusedOnly = MutableStateFlow(false)
  private val mutableQuery = MutableStateFlow("")
  val query: StateFlow<String> = mutableQuery

  val state: StateFlow<ListPayeesState> =
    retries
      .onStart { emit(Unit) }
      .flatMapLatest {
        combine(loader.observe(), unusedOnly, learning.observe(), mutableQuery) {
            payees,
            unusedOnly,
            isLearningEnabled,
            query ->
            if (payees.isEmpty()) {
              Empty
            } else {
              Success(payees.toImmutableList(), unusedOnly, isLearningEnabled, query.trim())
            }
          }
          .onStart<ListPayeesState> { emit(Loading) }
          .catch { e ->
            log.e(e) { "Failed loading payees" }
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

  fun toggleUnusedOnly() {
    unusedOnly.update { !it }
  }

  fun setLearningEnabled(enabled: Boolean) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = { learning.set(enabled) },
        onFailure = { e ->
          log.e(e) { "Failed setting category learning to $enabled" }
          mutableEvents.tryEmit(UpdateFailed)
        },
      )
    }
  }

  // Transfer payees can't be deleted, as upstream
  fun delete(payee: PayeeItem) {
    if (payee.isTransfer) return
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          budgetSync(tombstone(PAYEES, payee.id.value))
          mutableEvents.tryEmit(ListPayeesEvent.Deleted(payee))
        },
        onFailure = { e ->
          log.e(e) { "Failed deleting payee ${payee.id}" }
          mutableEvents.tryEmit(DeleteFailed)
        },
      )
    }
  }

  // The undo snackbar can outlive this screen, so the restore can't be tied to viewModelScope
  fun undoDelete(payee: PayeeItem) {
    budgetScope.launch {
      runCatchingCancellable(
        attempt = { budgetSync(untombstone(PAYEES, payee.id.value)) },
        onFailure = { e ->
          log.e(e) { "Failed restoring payee ${payee.id}" }
          mutableEvents.tryEmit(RestoreFailed)
        },
      )
    }
  }

  fun merge(payee: PayeeItem, into: PayeeItem) {
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          val merge = merger.merge(into.id, listOf(payee.id))
          if (merge == null) {
            log.w { "Nothing to merge from ${payee.id} into ${into.id}" }
            mutableEvents.tryEmit(MergeFailed)
          } else {
            mutableEvents.tryEmit(ListPayeesEvent.Merged(payee, into, merge))
          }
        },
        onFailure = { e ->
          log.e(e) { "Failed merging ${payee.id} into ${into.id}" }
          mutableEvents.tryEmit(MergeFailed)
        },
      )
    }
  }

  fun undoMerge(event: ListPayeesEvent.Merged) {
    budgetScope.launch {
      runCatchingCancellable(
        attempt = { merger.undo(event.merge) },
        onFailure = { e ->
          log.e(e) { "Failed undoing merge of ${event.payee.id}" }
          mutableEvents.tryEmit(RestoreFailed)
        },
      )
    }
  }

  fun toggleFavorite(payee: PayeeItem) {
    if (payee.isTransfer) return
    val favorite = !payee.isFavorite
    viewModelScope.launch {
      runCatchingCancellable(
        attempt = {
          budgetSync(localChange(PAYEES, payee.id.value, "favorite", favorite))
        },
        onFailure = { e ->
          log.e(e) { "Failed setting favorite=$favorite on ${payee.id}" }
          mutableEvents.tryEmit(UpdateFailed)
        },
      )
    }
  }
}

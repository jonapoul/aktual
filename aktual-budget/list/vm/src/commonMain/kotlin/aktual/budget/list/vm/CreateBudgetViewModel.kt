package aktual.budget.list.vm

import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.core.model.Token
import aktual.core.utils.defaultLanguageTag
import aktual.di.LoggedInScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppPreferences
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Sets a new budget up before it exists. Ported from upstream's
 * packages/desktop-client/src/components/manager/CreateBudget.tsx (actualbudget/actual#9976).
 */
@Stable
@ViewModelKey
@ContributesIntoMap(LoggedInScope::class)
class CreateBudgetViewModel
internal constructor(
  private val token: Token,
  private val preferences: AppPreferences,
  private val budgetListFetcher: BudgetListFetcher,
  private val reconciler: BudgetReconciler,
  private val opener: BudgetOpener,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableCreated = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  /** Emits once the new budget is open. */
  val created: Flow<Unit> = mutableCreated.asSharedFlow()

  private val mutableForm =
    MutableStateFlow(NewBudgetForm(detectBudgetFormats(defaultLanguageTag())))
  val form: StateFlow<NewBudgetForm> = mutableForm.asStateFlow()

  private val mutableState = MutableStateFlow<CreateBudgetState>(Idle)
  val state: StateFlow<CreateBudgetState> = mutableState.asStateFlow()

  private val mutableExistingNames = MutableStateFlow<ImmutableSet<String>?>(null)
  /** Null until they're loaded. */
  val existingNames: StateFlow<ImmutableSet<String>?> = mutableExistingNames.asStateFlow()

  init {
    viewModelScope.launch {
      // The server can be slow or unreachable, so don't wait for it
      setExistingNames(reconciler.reconcile(remote = null))
      val result = budgetListFetcher.fetchBudgets(token)
      if (result is Success) setExistingNames(reconciler.reconcile(result.userFiles))
    }
  }

  fun setForm(form: NewBudgetForm) = mutableForm.update { form }

  /** Creates the budget, then opens it. */
  fun create(name: String) {
    if (mutableState.value is Creating) return
    mutableState.update { Creating }
    viewModelScope.launch {
      val setup = mutableForm.value.toSetup(name)
      log.d(TAG) { "create $setup" }
      when (val result = opener.create(setup)) {
        Failed -> mutableState.update { Failed }
        is UploadFailed ->
          mutableState.update { CreateBudgetState.UploadFailed(result.id, result.failure) }
        is Created -> onOpened(result.id)
      }
    }
  }

  // After a failed upload, the budget is already open
  fun openCreatedBudget() {
    val state = mutableState.value as? UploadFailed ?: return
    viewModelScope.launch { onOpened(state.id) }
  }

  private suspend fun onOpened(id: BudgetId) {
    preferences.lastOpenedBudgetId.set(id)
    mutableCreated.emit(Unit)
  }

  private fun setExistingNames(budgets: List<Budget>) = mutableExistingNames.update {
    budgets.map(Budget::name).toImmutableSet()
  }

  private companion object {
    const val TAG = "CreateBudgetViewModel"
  }
}

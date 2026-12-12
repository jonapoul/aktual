package aktual.budget.list.vm

import aktual.api.model.sync.UserFile
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.directoryId
import aktual.budget.utils.ImportResult
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.UserId
import aktual.core.utils.mapState
import aktual.di.LoggedInScope
import aktual.di.RunLevelController
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppPreferences
import aktual.prefs.asStateFlow
import aktual.prefs.delete
import aktual.users.domain.CurrentUserHolder
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import java.io.InputStream
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.Eagerly
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(LoggedInScope::class)
class ListBudgetsViewModel
internal constructor(
  private val token: Token,
  private val preferences: AppPreferences,
  private val budgetListFetcher: BudgetListFetcher,
  private val reconciler: BudgetReconciler,
  private val runLevels: RunLevelController,
  private val opener: BudgetOpener,
  private val deleter: BudgetDeleter,
  currentUser: CurrentUserHolder,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableEvent = MutableSharedFlow<ListBudgetsEvent>(extraBufferCapacity = 1)
  val event: Flow<ListBudgetsEvent> = mutableEvent.asSharedFlow()

  val serverUrl: StateFlow<ServerUrl?> = preferences.serverUrl.asStateFlow(viewModelScope)

  val canManageUsers: StateFlow<Boolean> = currentUser.mapState { user ->
    user?.canManageUsers == true
  }

  // Hidden until the user is loaded, which needs the server anyway
  val canChangePassword: StateFlow<Boolean> = currentUser.mapState { user ->
    user?.canChangePassword == true
  }

  // Only set on multi-user servers, where budgets can belong to someone else
  val currentUserId: StateFlow<UserId?> = currentUser.mapState { user ->
    user?.takeIf { it.isMultiUser }?.userId
  }

  val passwordNeedsUpgrade: StateFlow<Boolean> = currentUser.mapState { user ->
    user?.passwordNeedsUpgrade == true
  }

  val userName: StateFlow<String?> = currentUser.mapState { user ->
    user?.displayName?.takeIf { it.isNotBlank() } ?: user?.userName?.takeIf { it.isNotBlank() }
  }

  private val fetchState =
    MutableStateFlow<FetchState>(FetchState.Pending(preferences.mostRecentNumBudgets.default))

  private val mutableQuery = MutableStateFlow("")
  val query: StateFlow<String> = mutableQuery.asStateFlow()

  val state: StateFlow<ListBudgetsState> =
    combine(fetchState, mutableQuery, preferences.lastOpenedBudgetId.asFlow(), ::toState)
      .stateIn(
        viewModelScope,
        Eagerly,
        ListBudgetsState.Loading(preferences.mostRecentNumBudgets.default),
      )

  private val mutableDeletingState = MutableStateFlow<DeletingState>(Inactive)
  val deletingState: StateFlow<DeletingState> = mutableDeletingState.asStateFlow()

  private val mutableCloseDialog = MutableSharedFlow<Boolean>()
  val closeDialog: SharedFlow<Boolean> = mutableCloseDialog.asSharedFlow()

  private val mutableImportState = MutableStateFlow<ImportBudgetState>(Idle)
  val importState: StateFlow<ImportBudgetState> = mutableImportState.asStateFlow()

  private val mutableCreateState = MutableStateFlow<CreateBudgetState>(Idle)
  val createState: StateFlow<CreateBudgetState> = mutableCreateState.asStateFlow()

  private var lastUserFiles: List<UserFile>? = null

  init {
    log.d { "init" }
    fetchState()

    // Periodically re-reconcile so newly downloaded / deleted local files update the list
    viewModelScope.launch {
      while (true) {
        delay(500.milliseconds)
        applyReconcile(lastUserFiles)
      }
    }
  }

  fun setQuery(query: String) = mutableQuery.update { query }

  fun retry() {
    log.d { "retry" }
    fetchState()
  }

  fun openBudget(budget: Budget) {
    log.d { "openBudget $budget" }
    viewModelScope.launch {
      if (opener.openLocally(budget)) {
        navToBudget(budget.directoryId)
      } else {
        // Downloads by cloud file ID, so encrypted budgets get their key asked for
        val cloudId = (budget as? Cloud)?.cloudFileId ?: budget.directoryId
        mutableEvent.emit(ListBudgetsEvent.ShowSyncSheet(cloudId, budget.name))
      }
    }
  }

  fun onSyncComplete(id: BudgetId) {
    viewModelScope.launch { navToBudget(id) }
  }

  private suspend fun navToBudget(id: BudgetId) {
    preferences.lastOpenedBudgetId.set(id)
    mutableEvent.emit(NavToBudget)
  }

  fun clearDeletingState() = mutableDeletingState.update { Inactive }

  fun deleteRemote(budget: Budget.Cloud) {
    log.d { "deleteRemote $budget" }
    mutableDeletingState.update { DeletingState.Active(deletingRemote = true) }
    viewModelScope.launch {
      deleter.deleteRemote(budget)
      clearDeletingState()
      mutableCloseDialog.emit(true)
      fetchState()
    }
  }

  /** The server copy was reset, so this one can't sync. Replace it with a fresh download. */
  fun redownload(budget: Budget.Detached) {
    log.d { "redownload $budget" }
    viewModelScope.launch {
      deleter.deleteLocal(budget.localId)
      applyReconcile(lastUserFiles)
      mutableEvent.emit(ListBudgetsEvent.ShowSyncSheet(budget.cloudFileId, budget.name))
    }
  }

  fun deleteLocal(id: BudgetId) {
    log.d { "deleteLocal $id" }
    mutableDeletingState.update { DeletingState.Active(deletingLocal = true) }
    viewModelScope.launch {
      deleter.deleteLocal(id)
      clearDeletingState()
      mutableCloseDialog.emit(true)
      applyReconcile(lastUserFiles)
    }
  }

  /** Imports a zip in Actual's export format as a new local budget, then opens it. */
  fun importZip(open: () -> InputStream) {
    if (mutableImportState.value is Importing) return
    mutableImportState.update { Importing }
    viewModelScope.launch {
      val (id, result) = opener.importZip(open)
      when (result) {
        is Success -> {
          mutableImportState.update { Idle }
          navToBudget(id)
        }
        is Failure ->
          mutableImportState.update { ImportBudgetState.Failed(result.toImportFailure()) }
      }
    }
  }

  // Leaves a running import alone, so reopening the dialog shows its progress
  fun clearImportFailure() = mutableImportState.update { if (it is Failed) Idle else it }

  private fun ImportResult.Failure.toImportFailure(): ImportFailure =
    when (this) {
      NotZipFile -> NotZip
      InvalidZipFile -> MissingFiles
      InvalidMetaFile -> BadMetadata
      is OtherFailure -> Unknown
    }

  /** Creates a new budget, then opens it. */
  fun createBudget(name: String, syncWithServer: Boolean) {
    if (mutableCreateState.value is Creating) return
    mutableCreateState.update { Creating }
    viewModelScope.launch {
      when (val result = opener.create(name, syncWithServer)) {
        Failed -> mutableCreateState.update { Failed }
        is UploadFailed ->
          mutableCreateState.update { CreateBudgetState.UploadFailed(result.id, result.failure) }
        is Created -> {
          mutableCreateState.update { Idle }
          navToBudget(result.id)
        }
      }
    }
  }

  // After a failed upload, the budget is already open
  fun openCreatedBudget() {
    val state = mutableCreateState.value as? UploadFailed ?: return
    mutableCreateState.update { Idle }
    viewModelScope.launch { navToBudget(state.id) }
  }

  // Leaves a running creation alone, so reopening the dialog shows its progress
  fun clearCreateFailure() = mutableCreateState.update {
    if (it is Failed) Idle else it
  }

  fun logOut() = clearToken(LogOut)

  // Keeps the server, so the user can log straight back in
  fun signOut() = clearToken(SignOut)

  private fun clearToken(event: ListBudgetsEvent) {
    viewModelScope.launch {
      preferences.token.delete()
      runLevels.onLoggedOut()
      mutableEvent.emit(event)
    }
  }

  private fun fetchState() {
    viewModelScope.launch {
      val mostRecentNumBudgets = preferences.mostRecentNumBudgets.get()
      fetchState.update { FetchState.Pending(mostRecentNumBudgets) }

      val result = budgetListFetcher.fetchBudgets(token)
      log.d(TAG) { "Fetch budgets result = $result" }
      val newState =
        when (result) {
          is Failure -> {
            // Even on failure, surface anything we already have locally as Unknown/Local
            val budgets = reconciler.reconcile(remote = null).toImmutableList()
            lastUserFiles = null
            if (budgets.isEmpty()) {
              FetchState.Failed(result.reason)
            } else {
              FetchState.Loaded(budgets, isOffline = true)
            }
          }

          is Success -> {
            lastUserFiles = result.userFiles
            val budgets = reconciler.reconcile(result.userFiles).toImmutableList()
            preferences.mostRecentNumBudgets.set(budgets.size)
            FetchState.Loaded(budgets, isOffline = false)
          }
        }
      fetchState.update { newState }
    }
  }

  private suspend fun applyReconcile(userFiles: List<UserFile>?) {
    if (fetchState.value !is Loaded) return
    val budgets = reconciler.reconcile(userFiles).toImmutableList()
    fetchState.update { current ->
      if (current is Loaded && current.budgets != budgets) {
        current.copy(budgets = budgets)
      } else {
        current
      }
    }
  }

  private fun toState(state: FetchState, query: String, lastOpenedId: BudgetId?): ListBudgetsState {
    val trimmed = query.trim()
    return when (state) {
      is Pending -> ListBudgetsState.Loading(state.numLoadingItems)
      is Failed -> ListBudgetsState.Failure(state.reason)
      is Loaded -> {
        val lastOpened =
          state.budgets
            .takeIf { trimmed.isEmpty() }
            ?.firstOrNull { it.directoryId == lastOpenedId && it.canBeLastOpened }
        val shown = state.budgets.filter { it != lastOpened && it.matches(trimmed) }
        ListBudgetsState.Success(
          budgets = state.budgets,
          onDevice = shown.filter { it.isOnDevice }.toImmutableList(),
          onServer = shown.filterNot { it.isOnDevice }.toImmutableList(),
          lastOpened = lastOpened,
          query = trimmed,
          isOffline = state.isOffline,
        )
      }
    }
  }

  private sealed interface FetchState {
    @JvmInline value class Pending(val numLoadingItems: Int) : FetchState

    @JvmInline value class Failed(val reason: String?) : FetchState

    data class Loaded(val budgets: ImmutableList<Budget>, val isOffline: Boolean) : FetchState
  }

  private companion object {
    const val TAG = "ListBudgetsViewModel"
  }
}

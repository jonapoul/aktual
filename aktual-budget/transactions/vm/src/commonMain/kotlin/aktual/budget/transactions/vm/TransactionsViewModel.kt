package aktual.budget.transactions.vm

import aktual.budget.accounts.domain.AccountUndo
import aktual.budget.banksync.domain.BankSyncSummary
import aktual.budget.db.Accounts
import aktual.budget.db.dao.ClearedBalances
import aktual.budget.model.AccountSpec
import aktual.budget.model.Amount
import aktual.budget.model.Condition
import aktual.budget.model.ConditionOp
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSearch
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsDensity
import aktual.budget.model.TransactionsSpec
import aktual.budget.rules.domain.ConditionEntities
import aktual.budget.rules.domain.ConditionEntitiesLoader
import aktual.budget.tags.domain.TagLabel
import aktual.budget.transactions.domain.SaveFilterResult
import aktual.budget.transactions.domain.SavedFilter
import aktual.budget.transactions.domain.SavedFilters
import aktual.budget.transactions.domain.TransactionFilters
import aktual.budget.transactions.domain.TransactionSorts
import aktual.budget.transactions.domain.TransactionUndo
import aktual.budget.transactions.vm.LoadedAccount.Loading
import aktual.budget.transactions.vm.LoadedAccount.SpecificAccount
import aktual.core.utils.combineStates
import aktual.core.utils.finally
import aktual.core.utils.mapState
import aktual.core.utils.runSuspendCatching
import aktual.core.utils.stateInCatching
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.asStateFlow
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.cachedIn
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@AssistedInject
// Injected, and one function per list action, search and saved filters
@Suppress("LongParameterList", "TooManyFunctions")
class TransactionsViewModel
internal constructor(
  @Assisted private val spec: TransactionsSpec,
  private val loader: TransactionsLoader,
  private val display: TransactionsDisplay,
  private val actions: TransactionsActions,
  private val bankSync: AccountBankSync,
  private val filters: TransactionFilters,
  private val savedFilters: SavedFilters,
  private val sorts: TransactionSorts,
  loadedAccountLoader: LoadedAccountLoader,
  conditionEntitiesLoader: ConditionEntitiesLoader,
  private val budgetScope: BudgetCoroutineScope,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(@Assisted spec: TransactionsSpec): TransactionsViewModel
  }

  private val mutableLoadedAccount = MutableStateFlow<LoadedAccount>(Loading)
  private val mutableToggledSplits =
    MutableStateFlow<PersistentSet<TransactionId>>(persistentSetOf())
  private val accountId = (spec.accountSpec as? AccountSpec.SpecificAccount)?.id
  private var currentPagingSource: PagingSource<PageKey, Transaction>? = null
  // Buffered, so an event sent while the screen is being recreated waits for it
  private val mutableEvents = Channel<TransactionsEvent>(Channel.BUFFERED)
  private var deleteJob: Job? = null
  private val deletingTransactions = mutableSetOf<TransactionId>()
  // The bank balance being reconciled against, while reconciling
  private val mutableReconcileTarget = MutableStateFlow<Amount?>(null)
  private val mutableReconcileBusy = MutableStateFlow(false)
  private var reconcileJob: Job? = null

  val loadedAccount: StateFlow<LoadedAccount> = mutableLoadedAccount.asStateFlow()

  val events: Flow<TransactionsEvent> = mutableEvents.receiveAsFlow()

  val density: StateFlow<TransactionsDensity> = display.density

  // Colours the #tags in each row's notes
  val tags: StateFlow<ImmutableList<TagLabel>> =
    loader.observeTags().stateInCatching(viewModelScope, persistentListOf()) { e ->
      log.w(e) { "Failed loading tags" }
    }

  val alternateRowColours: StateFlow<Boolean> =
    display.alternateRowColours.asStateFlow(viewModelScope)

  val expandSplits: StateFlow<Boolean> = display.expandSplits.asStateFlow(viewModelScope)

  // Null unless the list is a single account's, the only list these options apply to
  val accountOptions: StateFlow<AccountViewOptions?> =
    if (accountId == null) {
      MutableStateFlow(null)
    } else {
      display.observeAccountOptions(accountId).stateIn(viewModelScope, Eagerly, initialValue = null)
    }

  // Open accounts to switch to. Empty unless the list is a single account's or every account's
  val accountChoices: StateFlow<ImmutableList<AccountChoice>> =
    if (!spec.isAccountList || spec.accountSpec is Group) {
      MutableStateFlow(persistentListOf())
    } else {
      loadedAccountLoader.observeChoices().stateInCatching(viewModelScope, persistentListOf()) { e
        ->
        log.w(e) { "Failed loading accounts" }
      }
    }

  val sort: StateFlow<TransactionSort> = sorts.observe(spec)

  // Every row of a single account's list has the same account
  val sortFields: ImmutableList<TransactionSort.Field> =
    TransactionSort.Field.Entries.filter { it != Account || accountId == null }.toImmutableList()

  // An account's list shows a running balance if its option says so. Other lists that have a
  // balance always show it. It only makes sense in date order
  val showRunningBalance: StateFlow<Boolean> =
    combineStates(accountOptions, sort) { options, sort ->
      sort.field == Date && options?.showRunningBalance ?: (accountId == null)
    }

  private val accountClearedBalances: StateFlow<ClearedBalances?> =
    if (accountId == null) {
      MutableStateFlow(null)
    } else {
      loader
        .observeClearedBalances(accountId)
        .catch { e -> log.w(TAG, e) { "Failed loading cleared balances of $accountId" } }
        .stateIn(viewModelScope, Eagerly, initialValue = null)
    }

  // Shown while reconciling too, for the cleared balance being matched
  val clearedBalances: StateFlow<ClearedBalances?> =
    combineStates(accountClearedBalances, accountOptions, mutableReconcileTarget, ::balances)

  val reconciling: StateFlow<Reconciling?> =
    combineStates(
      mutableReconcileTarget,
      accountClearedBalances,
      mutableReconcileBusy,
      ::reconciling,
    )

  // Null until the account and its cleared balance have loaded
  val reconcileStart: StateFlow<ReconcileStart?> =
    combineStates(mutableLoadedAccount, accountClearedBalances, ::reconcileStart)

  // Reconciled rows show while reconciling, as upstream's do
  private val hideReconciled: StateFlow<Boolean> =
    combineStates(accountOptions, mutableReconcileTarget, ::hideReconciled)

  val canBankSync: StateFlow<Boolean> = mutableLoadedAccount.mapState {
    it is SpecificAccount && it.account.isLinked() && bankSync.isAvailable
  }

  val isBankSyncing: StateFlow<Boolean> = bankSync.isSyncing(accountId)

  val bankSyncFinished: Flow<BankSyncSummary> = bankSync.finished(accountId)

  // As typed, for the search field and filter chips. Shared by every account list
  val search: StateFlow<TransactionSearch> = filters.search

  // Only account lists can be searched. Tag, category and filtered lists ignore the search
  val canSearch: Boolean = spec.isAccountList

  // What the filter editor picks from and the chips are named by, kept up to date with new payees
  // and renames
  val conditionEntities: StateFlow<ConditionEntities?> =
    conditionEntitiesLoader
      .observe()
      .stateIn(viewModelScope, WhileSubscribed(STOP_TIMEOUT_MS), initialValue = null)

  val savedFiltersState: StateFlow<SavedFiltersState> =
    combine(savedFilters.observe(), filters.savedId, filters.search) { saved, id, search ->
        val applied = saved.firstOrNull { it.id == id }
        SavedFiltersState(
          filters = saved,
          applied = applied,
          isModified = applied != null && applied.conditions != search.conditions,
        )
      }
      .stateIn(viewModelScope, WhileSubscribed(STOP_TIMEOUT_MS), SavedFiltersState())

  // The search the list is narrowed by. The search field debounces typing, so this doesn't. Null
  // for an empty search, or a list that ignores it
  private val activeSearch: StateFlow<TransactionSearch?> =
    combine(
        filters.search.map { it.trimmed().text }.distinctUntilChanged(),
        filters.search.map { it.conditions }.distinctUntilChanged(),
        ::TransactionSearch,
      )
      .map(spec::activeSearch)
      .distinctUntilChanged()
      .stateIn(
        viewModelScope,
        Eagerly,
        initialValue = spec.activeSearch(filters.search.value.trimmed()),
      )

  // A filtered or searched list only holds part of each account, so it has no balance to show
  val showBalance: StateFlow<Boolean> = activeSearch.mapState(::hasBalance)

  val balance: StateFlow<Amount?> =
    if (spec.isAccountList) {
      loader.observeBalance(spec.accountSpec).stateIn(viewModelScope, Eagerly, initialValue = null)
    } else {
      MutableStateFlow(null)
    }

  // Shown in place of the balance on a filtered or searched list. Null on any other
  val total: StateFlow<Amount?> =
    combine(activeSearch, hideReconciled, ::Pair)
      .flatMapLatest { [search, hideReconciled] ->
        if (hasBalance(search)) flowOf(null) else observeTotal(search, hideReconciled)
      }
      .stateIn(viewModelScope, WhileSubscribed(STOP_TIMEOUT_MS), initialValue = null)

  // A tag list shows the matching parts of each split, with nothing to toggle
  val splitsPinnedOpen: Boolean = spec.tagSpec is SpecificTag

  // The splits toggled away from expandSplits: open ones if splits start closed, and closed ones if
  // they start open. Kept out of the paging data so a toggle doesn't reload the page, and survives
  // an invalidation
  val toggledSplits: StateFlow<ImmutableSet<TransactionId>> = mutableToggledSplits.asStateFlow()

  // A new search or sort starts a new pager, so the list starts from the top
  val pagingData: Flow<PagingData<Transaction>> =
    combine(activeSearch, sort, ::Pair)
      .flatMapLatest { [search, sort] ->
        Pager(
            config = PagingConfig(pageSize = PAGING_SIZE, enablePlaceholders = false),
            pagingSourceFactory = { buildPagingSource(search, sort) },
          )
          .flow
      }
      .cachedIn(viewModelScope)

  init {
    viewModelScope.launch {
      loadedAccountLoader.observe(spec).collect { loaded -> mutableLoadedAccount.update { loaded } }
    }

    // Toggles were made against the old default, so they start over with the new one
    viewModelScope.launch {
      expandSplits.drop(count = 1).collect { mutableToggledSplits.update { persistentSetOf() } }
    }

    // Hiding reconciled transactions changes the rows in the list
    viewModelScope.launch {
      hideReconciled.drop(count = 1).collect { currentPagingSource?.invalidate() }
    }

    // Invalidate PagingSource when transaction data changes.
    // Ignore the first item from the flow, that'll be the initial table state.
    viewModelScope.launch {
      loader.observeChanges().drop(count = 1).collect {
        log.d(TAG) { "Transactions table updated, invalidating paging source..." }
        currentPagingSource?.invalidate()
      }
    }

    if (accountId != null) {
      viewModelScope.launch { bankSync.markSeenWhileOpen(accountId) }
    }
  }

  fun setDensity(density: TransactionsDensity) {
    display.setDensity(density)
  }

  fun setAlternateRowColours(enabled: Boolean) {
    viewModelScope.launch { display.alternateRowColours.set(enabled) }
  }

  fun setExpandSplits(enabled: Boolean) {
    viewModelScope.launch { display.expandSplits.set(enabled) }
  }

  fun setAccountOption(option: AccountOption, enabled: Boolean) {
    val account = accountId ?: return
    viewModelScope.launch {
      runSuspendCatching { display.setAccountOption(account, option, enabled) }
        .onFailure { e -> log.w(TAG, e) { "Failed setting $option" } }
    }
  }

  fun setSort(sort: TransactionSort) = sorts.set(spec, sort)

  fun setQuery(text: String) = filters.setQuery(text)

  fun addCondition(condition: Condition) = filters.addCondition(condition)

  fun editCondition(index: Int, condition: Condition) = filters.editCondition(index, condition)

  fun removeCondition(index: Int) = filters.removeCondition(index)

  fun setConditionsOp(op: ConditionOp) = filters.setConditionsOp(op)

  fun clearFilters() = filters.reset()

  fun clearConditions() = filters.clearConditions()

  fun applySavedFilter(filter: SavedFilter) = filters.apply(filter)

  fun saveFilter(name: String) = saveFilter {
    savedFilters.create(name, filters.search.value.conditions)
  }

  // Saves the current conditions over the applied filter's
  fun updateSavedFilter() {
    val applied = savedFiltersState.value.applied ?: return
    saveFilter { savedFilters.update(applied.id, applied.name, filters.search.value.conditions) }
  }

  // Renames the applied filter, keeping its saved conditions
  fun renameSavedFilter(name: String) {
    val applied = savedFiltersState.value.applied ?: return
    saveFilter { savedFilters.update(applied.id, name, applied.conditions) }
  }

  fun deleteSavedFilter() {
    val applied = savedFiltersState.value.applied ?: return
    viewModelScope.launch {
      runSuspendCatching { savedFilters.delete(applied.id) }
        .onFailure { e -> log.e(TAG, e) { "Failed deleting filter ${applied.id}" } }
    }
  }

  private fun saveFilter(save: suspend () -> SaveFilterResult) {
    viewModelScope.launch {
      runSuspendCatching { onSaveFilterResult(save()) }
        .onFailure { e ->
          log.e(TAG, e) { "Failed saving filter" }
          mutableEvents.trySend(SaveFilterFailed)
        }
    }
  }

  private fun onSaveFilterResult(result: SaveFilterResult) {
    when (result) {
      is Saved -> filters.saved(result.id)
      is NameTaken -> mutableEvents.trySend(TransactionsEvent.FilterNameTaken(result.name))
      is ConditionsTaken ->
        mutableEvents.trySend(TransactionsEvent.FilterConditionsTaken(result.name))
      NameRequired -> log.w { "Not saving a filter without a name" }
    }
  }

  fun toggleSplit(id: TransactionId) {
    mutableToggledSplits.update { ids -> if (id in ids) ids.removing(id) else ids.adding(id) }
  }

  fun bankSync() {
    val account = accountId ?: return
    bankSync.start(account)
  }

  fun deleteAccount() {
    val account = accountId ?: return
    if (deleteJob?.isActive == true) return
    deleteJob = viewModelScope.launch {
      runSuspendCatching {
        val loginRemoved = actions.deleteAccount(account)
        log.i(TAG) { "Deleted account $account" }
        mutableEvents.trySend(if (loginRemoved) AccountDeleted else AccountDeletedBankLoginKept)
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed deleting account $account" }
          mutableEvents.trySend(DeleteAccountFailed)
        }
    }
  }

  fun reopenAccount() {
    val account = (loadedAccount.value as? SpecificAccount)?.account ?: return
    viewModelScope.launch {
      runSuspendCatching {
        val undo = actions.reopenAccount(account.id)
        mutableEvents.trySend(TransactionsEvent.AccountReopened(account.name.orEmpty(), undo))
      }
        .onFailure { e -> onAccountChangeFailed(e, "reopening ${account.id}") }
    }
  }

  // Closing or reopening the account. Not tied to viewModelScope, as undoDelete
  fun undoAccountChange(undo: AccountUndo) {
    budgetScope.launch {
      runSuspendCatching { actions.undo(undo) }
        .onFailure { e -> onAccountChangeFailed(e, "undoing account change") }
    }
  }

  private fun onAccountChangeFailed(e: Throwable, description: String) {
    log.e(TAG, e) { "Failed $description" }
    mutableEvents.trySend(AccountChangeFailed)
  }

  fun deleteTransaction(id: TransactionId) {
    if (!deletingTransactions.add(id)) return
    viewModelScope.launch {
      runSuspendCatching {
        val undo = actions.deleteTransaction(id)
        mutableEvents.trySend(TransactionsEvent.TransactionDeleted(undo))
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed deleting transaction $id" }
          mutableEvents.trySend(DeleteTransactionFailed)
        }
        .finally { deletingTransactions -= id }
    }
  }

  // The undo snackbar can outlive this screen, so the restore can't be tied to viewModelScope
  fun undoDelete(undo: TransactionUndo) {
    budgetScope.launch {
      runSuspendCatching { actions.undo(undo) }
        .onFailure { e ->
          log.e(TAG, e) { "Failed restoring transaction" }
          mutableEvents.trySend(RestoreTransactionFailed)
        }
    }
  }

  fun startReconciling(target: Amount) {
    if (accountId == null) return
    mutableReconcileTarget.update { target }
  }

  fun setCleared(id: TransactionId, cleared: Boolean) =
    reconcile("Failed setting $id cleared") { actions.setCleared(id, cleared) }

  fun unlockTransaction(id: TransactionId) =
    reconcile("Failed unlocking $id") { actions.unlock(id) }

  // notes is the adjustment's, in the user's language as upstream writes it
  fun createReconcileAdjustment(notes: String) {
    val account = accountId ?: return
    val difference = reconciling.value?.difference ?: return
    if (difference == Zero) return
    reconcile("Failed adding adjustment to $account") {
      actions.createAdjustment(account, difference, notes)
    }
  }

  fun finishReconciling() {
    val account = accountId ?: return
    val target = mutableReconcileTarget.value ?: return
    reconcile("Failed finishing reconciling $account") {
      val now = actions.finishReconciling(account, target)
      mutableReconcileTarget.update { null }
      mutableLoadedAccount.update { loaded ->
        if (loaded is SpecificAccount) {
          SpecificAccount(loaded.account.copy(last_reconciled = now))
        } else {
          loaded
        }
      }
    }
  }

  // One write at a time, so a double tap can't add two adjustments
  private fun reconcile(failure: String, block: suspend () -> Unit) {
    if (reconcileJob?.isActive == true) return
    reconcileJob = viewModelScope.launch {
      mutableReconcileBusy.update { true }
      runSuspendCatching(block)
        .onFailure { e ->
          log.e(TAG, e) { failure }
          mutableEvents.trySend(ReconcileFailed)
        }
        .finally { mutableReconcileBusy.update { false } }
    }
  }

  private fun hasBalance(search: TransactionSearch?) = spec.isAccountList && search == null

  private fun observeTotal(search: TransactionSearch?, hideReconciled: Boolean): Flow<Amount?> =
    loader.observeChanges().mapLatest {
      runSuspendCatching { loader.total(spec, hideReconciled, search) }
        .onFailure { e -> log.w(TAG, e) { "Failed loading total" } }
        .getOrNull()
    }

  private fun buildPagingSource(search: TransactionSearch?, sort: TransactionSort) =
    loader.pagingSource(spec, hideReconciled.value, search, sort).also { currentPagingSource = it }

  // As the bank sync screen decides it
  private fun Accounts.isLinked() = account_sync_source != null && account_id != null

  private companion object {
    const val TAG = "TransactionsViewModel"
  }
}

private const val STOP_TIMEOUT_MS = 5_000L

// Whitespace around the text matches nothing, so it doesn't make a different search
private fun TransactionSearch.trimmed() = copy(text = text.trim())

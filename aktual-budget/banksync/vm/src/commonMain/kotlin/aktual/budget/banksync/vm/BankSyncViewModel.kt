package aktual.budget.banksync.vm

import aktual.api.client.BankSyncApi
import aktual.api.model.banksync.BankSyncStatusResponse
import aktual.budget.banksync.domain.BankSyncController
import aktual.budget.banksync.domain.BankSyncProgress
import aktual.budget.banksync.domain.BankSyncSummary
import aktual.budget.banksync.domain.canBankSync
import aktual.budget.banksync.domain.supportsApiKeys
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSyncSource
import aktual.budget.model.BudgetId
import aktual.core.model.BudgetServer
import aktual.core.model.isApiKeySession
import aktual.core.utils.finally
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Each open account's bank sync link, grouped by provider, and syncing them. Syncs run in
 * [BankSyncController] rather than here, so they carry on after the screen closes.
 *
 * See packages/desktop-client/src/components/mobile/banksync/MobileBankSyncPage.tsx
 */
@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class BankSyncViewModel
internal constructor(
  private val accountDao: AccountDao,
  private val transactionDao: TransactionDao,
  private val api: BankSyncApi,
  private val controller: BankSyncController,
  private val server: BudgetServer,
  budgetId: BudgetId,
  private val clock: Clock,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableAccounts = MutableStateFlow<LoadedAccounts>(None)
  private val mutableStatuses =
    MutableStateFlow<PersistentMap<AccountSyncSource, BankSyncProviderStatus>>(persistentMapOf())
  private val mutableIsLoading = MutableStateFlow(true)
  private val mutableFailure = MutableStateFlow<String?>(null)
  private var loadJob: Job? = null
  private val canSync = server.canBankSync(budgetId)

  private val mutableEvents =
    MutableSharedFlow<BankSyncEvent>(extraBufferCapacity = 1, onBufferOverflow = DROP_OLDEST)
  val events: SharedFlow<BankSyncEvent> = mutableEvents.asSharedFlow()

  val state: StateFlow<BankSyncState> =
    viewModelScope.launchMolecule(Immediate) {
      val accounts by mutableAccounts.collectAsState()
      val statuses by mutableStatuses.collectAsState()
      val isLoading by mutableIsLoading.collectAsState()
      val failure by mutableFailure.collectAsState()
      val progress by controller.progress.collectAsState()
      when {
        isLoading -> Loading
        failure != null -> Failure(failure)
        accounts.isEmpty() -> Empty(canSync = server is Remote)
        else ->
          accounts.toSuccess(statuses, progress, canSync = canSync, canLink = server is Remote)
      }
    }

  init {
    reload()

    // Show what changed, wherever the sync was started from
    viewModelScope.launch {
      controller.finished.collect { results ->
        reload(showLoading = false)
        BankSyncSummary.of(results, transactionDao::sortIds)?.let {
          mutableEvents.tryEmit(BankSyncEvent.Finished(it))
        }
      }
    }
  }

  /** Syncs every linked account, unless a sync is already running. */
  fun syncAll() {
    if (!controller.start()) log.d { "Bank sync already running" }
  }

  fun sync(account: AccountId) {
    if (!controller.start(setOf(account))) log.d { "Bank sync already running" }
  }

  fun reload(showLoading: Boolean = true) {
    if (showLoading) mutableIsLoading.update { true }
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      val sources =
        runSuspendCatching(::loadLinkedSources)
          .onFailure { e ->
            log.e(TAG, e) { "Failed loading bank sync accounts" }
            mutableFailure.update { e.requireMessage() }
          }
          .finally { mutableIsLoading.update { false } }
          .getOrDefault(emptySet())

      // Show the accounts straight away, then fill in each provider's status as it arrives
      checkProviders(sources)
    }
  }

  private suspend fun loadLinkedSources(): Set<AccountSyncSource> {
    val accounts = loadAccounts()
    mutableAccounts.update { accounts }
    mutableFailure.update { null }
    return accounts.linked.keys
  }

  private suspend fun loadAccounts(): LoadedAccounts {
    val now = clock.now()
    val (linked, unlinked) = accountDao.getBankSyncAccounts().partition { it.isLinked }
    val groups =
      linked
        .groupBy { requireNotNull(it.account_sync_source) }
        .mapValues { (_, rows) -> rows.map { it.toBankSyncAccount(now) }.toImmutableList() }
    return LoadedAccounts(
      linked = groups,
      unlinked = unlinked.map { it.toBankSyncAccount(now) }.toImmutableList(),
    )
  }

  private suspend fun checkProviders(sources: Set<AccountSyncSource>) {
    if (!canSync) {
      mutableStatuses.update {
        sources.associateWith { BankSyncProviderStatus.NoServer }.toPersistentMap()
      }
      return
    }

    // keep any status we already know, so a silent reload doesn't flash back to "checking"
    mutableStatuses.update { current ->
      sources.associateWith { current[it] ?: Checking }.toPersistentMap()
    }

    coroutineScope {
      for (source in sources) {
        if (server.isApiKeySession && !source.supportsApiKeys) {
          mutableStatuses.update { it.putting(source, NeedsPassword) }
          continue
        }
        launch {
          val status = fetchStatus(source)
          mutableStatuses.update { it.putting(source, status) }
        }
      }
    }
  }

  private suspend fun fetchStatus(source: AccountSyncSource): BankSyncProviderStatus =
    runSuspendCatching {
      status(source)
    }
    .onFailure { e -> log.w(e) { "Failed checking bank sync status for $source" } }
    .getOrDefault(Failed)

  private suspend fun status(source: AccountSyncSource): BankSyncProviderStatus =
    when (val response = api.status(source)) {
      is BankSyncStatusResponse.Success -> if (response.configured) Configured else NotConfigured
      is Rejected -> {
        log.w { "Bank sync status for $source rejected: $response" }
        Failed
      }
    }

  private companion object {
    const val TAG = "BankSyncViewModel"
  }
}

private class LoadedAccounts(
  val linked: Map<AccountSyncSource, ImmutableList<BankSyncAccount>>,
  val unlinked: ImmutableList<BankSyncAccount>,
) {
  fun isEmpty() = linked.isEmpty() && unlinked.isEmpty()

  fun toSuccess(
    statuses: Map<AccountSyncSource, BankSyncProviderStatus>,
    progress: BankSyncProgress,
    canSync: Boolean,
    canLink: Boolean,
  ): Success {
    val syncing = if (progress.isRunning) progress.pending.toSet() else emptySet()
    return Success(
      providers =
        linked.entries
          // same order as upstream's groupBankSyncAccounts()
          .sortedBy { (source, _) -> source.value.lowercase() }
          .map { (source, accounts) ->
            BankSyncProvider(
              source = source,
              status = statuses[source] ?: Checking,
              accounts =
                if (syncing.isEmpty()) {
                  accounts
                } else {
                  accounts.map { it.copy(isSyncing = it.id in syncing) }.toImmutableList()
                },
            )
          }
          .toImmutableList(),
      unlinked = unlinked,
      canSync = canSync,
      canLink = canLink,
      isSyncing = progress.isRunning,
    )
  }

  companion object {
    val None = LoadedAccounts(linked = emptyMap(), unlinked = persistentListOf())
  }
}

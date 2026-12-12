package aktual.budget.banksync.vm.providers

import aktual.api.client.BankSyncApi
import aktual.budget.banksync.domain.BankSyncProviderSetup
import aktual.budget.banksync.vm.BankSyncProviderStatus
import aktual.budget.model.AccountSyncSource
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
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Whether each bank sync provider has credentials on the server, to set them up or clear them.
 *
 * See packages/desktop-client/src/components/banksync/index.tsx
 */
@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class BankSyncProvidersViewModel
internal constructor(
  private val api: BankSyncApi,
  private val setup: BankSyncProviderSetup,
  private val server: BudgetServer,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableStatuses =
    MutableStateFlow(PROVIDERS.associateWith { BankSyncProviderStatus.Checking })
  private val mutableResetting = MutableStateFlow<AccountSyncSource?>(null)
  private var refreshJob: Job? = null

  private val mutableEvents =
    MutableSharedFlow<BankSyncProvidersEvent>(
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<BankSyncProvidersEvent> = mutableEvents.asSharedFlow()

  val state: StateFlow<BankSyncProvidersState> =
    viewModelScope.launchMolecule(Immediate) {
      val statuses by mutableStatuses.collectAsState()
      val resetting by mutableResetting.collectAsState()
      if (server.isApiKeySession) {
        BankSyncProvidersState.ApiKeySession
      } else if (server is Remote) {
        BankSyncProvidersState.Loaded(
          providers =
            PROVIDERS.map { BankSyncProviderItem(it, statuses.getValue(it)) }.toImmutableList(),
          resetting = resetting,
        )
      } else {
        BankSyncProvidersState.NoServer
      }
    }

  init {
    refresh()
  }

  fun refresh() {
    if (server !is Remote || server.isApiKeySession || refreshJob?.isActive == true) return
    refreshJob = viewModelScope.launch {
      for (source in PROVIDERS) {
        launch {
          val status = fetchStatus(source)
          mutableStatuses.update { it + (source to status) }
        }
      }
    }
  }

  fun reset(source: AccountSyncSource) {
    if (!mutableResetting.compareAndSet(expect = null, update = source)) return
    viewModelScope.launch {
      val event = runSuspendCatching {
        resetSource(source)
      }
        .finally { mutableResetting.update { null } }
        .getOrElse { e ->
          log.e(TAG, e) { "Failed resetting $source" }
          BankSyncProvidersEvent.ResetFailed(SetupError.Other(e.requireMessage()))
        }
      mutableEvents.emit(event)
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
      is Success -> if (response.configured) Configured else NotConfigured
      is Rejected -> {
        log.w { "Bank sync status for $source rejected: $response" }
        Failed
      }
    }

  private suspend fun resetSource(source: AccountSyncSource): BankSyncProvidersEvent =
    when (val response = setup.reset(source)) {
      Success -> {
        mutableStatuses.update { it + (source to BankSyncProviderStatus.NotConfigured) }
        Reset
      }
      is Failed -> {
        log.w { "Resetting $source refused: $response" }
        BankSyncProvidersEvent.ResetFailed(response.toSetupError())
      }
    }

  private companion object {
    const val TAG = "BankSyncProvidersViewModel"

    // As upstream lists them
    val PROVIDERS: List<AccountSyncSource> =
      listOf(GoCardless, EnableBanking, SimpleFin, PluggyAi, Akahu)
  }
}

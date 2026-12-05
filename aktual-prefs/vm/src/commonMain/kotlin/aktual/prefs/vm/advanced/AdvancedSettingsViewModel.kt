package aktual.prefs.vm.advanced

import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.DbMetadataKey.Companion.Id
import aktual.budget.transactions.domain.RepairResult
import aktual.budget.transactions.domain.TransactionRepairer
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSyncResetter
import aktual.budget.utils.ResetSyncResult
import aktual.core.utils.combineStates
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class AdvancedSettingsViewModel
internal constructor(
  private val repairer: TransactionRepairer,
  private val resetter: BudgetSyncResetter,
  private val budgetScope: BudgetCoroutineScope,
  localPreferences: BudgetLocalPreferences,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val repair = MutableStateFlow<RepairState>(Idle)
  private val resetSync = MutableStateFlow<ResetSyncState>(ResetSyncState.Idle)

  val state: StateFlow<AdvancedSettingsState> =
    combineStates(localPreferences, repair, resetSync) { metadata, repair, resetSync ->
      AdvancedSettingsState(
        budgetId = metadata[Id],
        syncId = metadata[GroupId],
        repair = repair,
        canResetSync = metadata[CloudFileId] != null,
        resetSync = resetSync,
      )
    }

  fun requestResetSync() = resetSync.update { if (it.isBusy) it else Confirming }

  fun dismissResetSync() =
    resetSync.update { if (it == Confirming) Idle else it }

  fun confirmResetSync() {
    if (resetSync.value != Confirming) return
    resetSync.update { Running }

    // Runs in the budget's scope, since stopping halfway leaves the budget unsynced
    val result = budgetScope.async { resetter.reset() }
    viewModelScope.launch {
      val newState =
        runCatchingCancellable(
          attempt = { result.await().toState() },
          onFailure = { e ->
            log.e(e) { "Failed resetting sync" }
            ResetSyncState.Failed(ResetSyncError.Other(e.message.orEmpty()))
          },
        )
      resetSync.update { newState }
    }
  }

  private val ResetSyncState.isBusy: Boolean
    get() = this == Confirming || this == Running

  private fun ResetSyncResult.toState(): ResetSyncState =
    when (this) {
      is ResetSyncResult.Success -> ResetSyncState.Done(droppedMessages)
      is ResetSyncResult.Failure -> ResetSyncState.Failed(toError())
    }

  private fun ResetSyncResult.Failure.toError(): ResetSyncError =
    when (this) {
      NoServer -> ResetSyncError.Other("no-server")
      Unreachable -> ResetSyncError.Unreachable
      FileHasNewKey -> ResetSyncError.FileHasNewKey
      is UploadFailed -> ResetSyncError.UploadFailed
      is Rejected ->
        when (reason) {
          UNAUTHORIZED,
          TOKEN_EXPIRED -> NotLoggedIn
          FILE_ACCESS_NOT_ALLOWED -> NotAllowed
          else -> ResetSyncError.Other(reason)
        }
    }

  fun repairTransactions() {
    if (repair.value == Running) return
    repair.update { Running }
    viewModelScope.launch {
      val result =
        runCatchingCancellable(
          attempt = { repairer.repair().toState() },
          onFailure = { e ->
            log.e(e) { "Failed repairing transactions" }
            RepairState.Failed
          },
        )
      repair.update { result }
    }
  }

  private fun RepairResult.toState() =
    RepairState.Done(
      blankPayees = blankPayees,
      cleared = cleared,
      deleted = deleted,
      transfers = transfers,
      nonParentErrors = nonParentErrors,
      categorisedParents = categorisedParents,
      mismatchedSplits = mismatchedSplits.toImmutableList(),
    )

  private companion object {
    // Rejection reasons from packages/sync-server/src/app-sync.ts and util/validate-user.ts
    const val UNAUTHORIZED = "unauthorized"
    const val TOKEN_EXPIRED = "token-expired"
    const val FILE_ACCESS_NOT_ALLOWED = "file-access-not-allowed"
  }
}

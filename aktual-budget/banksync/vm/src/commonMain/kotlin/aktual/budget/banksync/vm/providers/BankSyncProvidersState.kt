package aktual.budget.banksync.vm.providers

import aktual.budget.banksync.vm.BankSyncProviderStatus
import aktual.budget.model.AccountSyncSource
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface BankSyncProvidersState {
  value object NoServer : BankSyncProvidersState

  // Setting up providers needs a password session, which an API key isn't
  value object ApiKeySession : BankSyncProvidersState

  @Immutable
  data class Loaded(
    val providers: ImmutableList<BankSyncProviderItem>,
    val resetting: AccountSyncSource? = null,
  ) : BankSyncProvidersState
}

@Immutable
value class BankSyncProviderItem(val source: AccountSyncSource, val status: BankSyncProviderStatus)

sealed interface BankSyncProvidersEvent {
  value object Reset : BankSyncProvidersEvent

  @JvmInline value class ResetFailed(val error: SetupError) : BankSyncProvidersEvent
}

@Immutable
sealed interface SetupError {
  value object NotAdmin : SetupError

  value object LoggedOut : SetupError

  value object NoBudgetAccess : SetupError

  @JvmInline value class Other(val cause: String?) : SetupError
}

package aktual.budget.banksync.ui

import aktual.budget.banksync.domain.ProviderCredential
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface BankSyncProviderSetupAction

internal value object CloseSetup : BankSyncProviderSetupAction

internal value object SaveSetup : BankSyncProviderSetupAction

internal value class SetCredential(val credential: ProviderCredential, val value: String) :
  BankSyncProviderSetupAction

@JvmInline internal value class OpenProviderSite(val url: String) : BankSyncProviderSetupAction

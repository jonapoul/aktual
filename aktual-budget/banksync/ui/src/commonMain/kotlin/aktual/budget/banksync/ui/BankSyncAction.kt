package aktual.budget.banksync.ui

import aktual.budget.model.AccountId
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface BankSyncAction

internal value object Reload : BankSyncAction

internal value object SyncAll : BankSyncAction

internal value object AddAccount : BankSyncAction

internal value object OpenProviders : BankSyncAction, LinkBankAccountAction

@JvmInline internal value class SyncAccount(val id: AccountId) : BankSyncAction

@JvmInline internal value class OpenSettings(val id: AccountId) : BankSyncAction

@JvmInline internal value class OpenLink(val id: AccountId) : BankSyncAction

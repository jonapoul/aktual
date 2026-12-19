package aktual.budget.banksync.ui

import aktual.budget.banksync.vm.link.LoginAccountType
import aktual.budget.model.AccountSyncSource
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface LinkBankAccountAction

internal value object CloseLink : LinkBankAccountAction

internal value object RetryListing : LinkBankAccountAction

@JvmInline
internal value class SelectProvider(val source: AccountSyncSource) : LinkBankAccountAction

@JvmInline internal value class LinkTo(val accountId: String) : LinkBankAccountAction

@JvmInline internal value class SetOffBudget(val offBudget: Boolean) : LinkBankAccountAction

@JvmInline internal value class SelectCountry(val country: String) : LinkBankAccountAction

@JvmInline
internal value class SelectAccountType(val type: LoginAccountType) : LinkBankAccountAction

@JvmInline internal value class LogIn(val bankId: String) : LinkBankAccountAction

internal value object ReopenLogin : LinkBankAccountAction

internal value object CancelLogin : LinkBankAccountAction

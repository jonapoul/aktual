package aktual.budget.banksync.ui

import aktual.budget.banksync.vm.link.LoginAccountType
import aktual.budget.model.AccountSyncSource
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface LinkBankAccountAction

internal data object CloseLink : LinkBankAccountAction

internal data object RetryListing : LinkBankAccountAction

@JvmInline
internal value class SelectProvider(val source: AccountSyncSource) : LinkBankAccountAction

@JvmInline internal value class LinkTo(val accountId: String) : LinkBankAccountAction

@JvmInline internal value class SetOffBudget(val offBudget: Boolean) : LinkBankAccountAction

@JvmInline internal value class SelectCountry(val country: String) : LinkBankAccountAction

@JvmInline
internal value class SelectAccountType(val type: LoginAccountType) : LinkBankAccountAction

@JvmInline internal value class LogIn(val bankId: String) : LinkBankAccountAction

internal data object ReopenLogin : LinkBankAccountAction

internal data object CancelLogin : LinkBankAccountAction

package aktual.budget.accounts.ui

import aktual.budget.model.AccountGroupId
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface CreateAccountAction

internal value object NavigateBack : CreateAccountAction

internal value object Create : CreateAccountAction

internal value object DismissSaveError : CreateAccountAction

@JvmInline internal value class SetName(val name: String) : CreateAccountAction

@JvmInline internal value class SetBalance(val balance: String) : CreateAccountAction

@JvmInline internal value class SetOffBudget(val offBudget: Boolean) : CreateAccountAction

@JvmInline internal value class SetGroup(val group: AccountGroupId?) : CreateAccountAction

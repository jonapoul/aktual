package aktual.budget.sync.components

import aktual.core.model.Password

internal sealed interface SyncBudgetAction

internal value object Retry : SyncBudgetAction

internal value class EnterKeyPassword(val input: Password) : SyncBudgetAction

internal value object ConfirmKeyPassword : SyncBudgetAction

internal value object LearnMore : SyncBudgetAction

internal value object Cancel : SyncBudgetAction

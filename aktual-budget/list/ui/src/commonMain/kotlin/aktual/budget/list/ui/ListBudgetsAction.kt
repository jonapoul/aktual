package aktual.budget.list.ui

import aktual.budget.model.Budget
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface ListBudgetsAction

internal value object Reload : ListBudgetsAction

internal value object ChangePassword : ListBudgetsAction

internal value object CreateBudget : ListBudgetsAction

internal value object ImportBudget : ListBudgetsAction

internal value object LogOut : ListBudgetsAction

internal value object OpenAbout : ListBudgetsAction

internal value object OpenInBrowser : ListBudgetsAction

internal value object OpenSettings : ListBudgetsAction

internal value object OpenServerMetrics : ListBudgetsAction

internal value object OpenUsers : ListBudgetsAction

internal value object SignOut : ListBudgetsAction

internal value object OpenSearch : ListBudgetsAction

internal value object CloseSearch : ListBudgetsAction

@JvmInline internal value class SetQuery(val query: String) : ListBudgetsAction

@JvmInline internal value class Open(val budget: Budget) : ListBudgetsAction

@JvmInline internal value class Delete(val budget: Budget) : ListBudgetsAction

@JvmInline internal value class Redownload(val budget: Budget.Detached) : ListBudgetsAction

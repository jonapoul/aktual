package aktual.budget.list.ui

import aktual.budget.model.Budget
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface ListBudgetsAction

internal data object Reload : ListBudgetsAction

internal data object ChangePassword : ListBudgetsAction

internal data object CreateBudget : ListBudgetsAction

internal data object ImportBudget : ListBudgetsAction

internal data object LogOut : ListBudgetsAction

internal data object OpenAbout : ListBudgetsAction

internal data object OpenInBrowser : ListBudgetsAction

internal data object OpenSettings : ListBudgetsAction

internal data object OpenServerMetrics : ListBudgetsAction

internal data object OpenUsers : ListBudgetsAction

internal data object SignOut : ListBudgetsAction

internal data object OpenSearch : ListBudgetsAction

internal data object CloseSearch : ListBudgetsAction

@JvmInline internal value class SetQuery(val query: String) : ListBudgetsAction

@JvmInline internal value class Open(val budget: Budget) : ListBudgetsAction

@JvmInline internal value class Delete(val budget: Budget) : ListBudgetsAction

@JvmInline internal value class Redownload(val budget: Budget.Detached) : ListBudgetsAction

package aktual.about.ui.storage

import aktual.budget.model.BudgetId
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface ManageStorageAction

internal value object NavBack : ManageStorageAction

internal value object Reload : ManageStorageAction

internal value object OpenLogs : ManageStorageAction

internal value object RequestClearAllFiles : ManageStorageAction

internal value class RequestClearBudget(val id: BudgetId, val name: String) : ManageStorageAction

internal value object RequestClearCache : ManageStorageAction

internal value object RequestClearLogs : ManageStorageAction

internal value object RequestClearPreferences : ManageStorageAction

internal value object ConfirmClearAllFiles : ManageStorageAction

@JvmInline internal value class ConfirmClearBudget(val id: BudgetId) : ManageStorageAction

internal value object ConfirmClearCache : ManageStorageAction

internal value object ConfirmClearLogs : ManageStorageAction

internal value object ConfirmClearPreferences : ManageStorageAction

internal value object DismissSheet : ManageStorageAction

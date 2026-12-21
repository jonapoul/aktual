package aktual.about.vm

import aktual.budget.model.BudgetId
import aktual.core.model.Bytes
import aktual.core.model.Percent
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ManageStorageState {
  data object Loading : ManageStorageState

  data class Loaded(
    val totalSize: Bytes,
    val percentTotalStorage: Percent,
    val budgets: ImmutableList<BudgetStorageItem>,
    val cacheSize: Bytes,
    val logsSize: Bytes,
    val apiLogSize: Bytes,
    val preferencesSize: Bytes,
    val otherSize: Bytes,
    val sheet: StorageSheet = None,
  ) : ManageStorageState
}

@Immutable data class BudgetStorageItem(val id: BudgetId, val name: String, val size: Bytes)

@Immutable
sealed interface StorageSheet {
  data object None : StorageSheet

  data object ConfirmClearAllFiles : StorageSheet

  data class ConfirmClearBudget(val id: BudgetId, val name: String) : StorageSheet

  data object ConfirmClearCache : StorageSheet

  data object ConfirmClearLogs : StorageSheet

  data object ConfirmClearApiLog : StorageSheet

  data object ConfirmClearPreferences : StorageSheet
}

package aktual.about.vm

import aktual.budget.model.BudgetId
import aktual.core.model.Bytes
import aktual.core.model.Percent
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ManageStorageState {
  value object Loading : ManageStorageState

  data class Loaded(
    val totalSize: Bytes,
    val percentTotalStorage: Percent,
    val budgets: ImmutableList<BudgetStorageItem>,
    val cacheSize: Bytes,
    val logsSize: Bytes,
    val preferencesSize: Bytes,
    val otherSize: Bytes,
    val sheet: StorageSheet = None,
  ) : ManageStorageState
}

@Immutable value class BudgetStorageItem(val id: BudgetId, val name: String, val size: Bytes)

@Immutable
sealed interface StorageSheet {
  value object None : StorageSheet

  value object ConfirmClearAllFiles : StorageSheet

  value class ConfirmClearBudget(val id: BudgetId, val name: String) : StorageSheet

  value object ConfirmClearCache : StorageSheet

  value object ConfirmClearLogs : StorageSheet

  value object ConfirmClearPreferences : StorageSheet
}

package aktual.budget.transactions.vm.edit

import aktual.budget.db.dao.DatabaseTables.PREFERENCES
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.model.DbMetadataKey.Companion.BudgetShowHiddenCategories
import aktual.budget.model.SyncedPrefKey.Global.SyncTransferDate
import aktual.budget.model.localChange
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.core.utils.mapState
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

@Inject
internal class EditorPreferences(
  private val localPreferences: BudgetLocalPreferences,
  private val preferencesDao: PreferencesDao,
  private val budgetSync: BudgetSync,
) {
  val showHiddenCategories: StateFlow<Boolean> = localPreferences.mapState {
    it[BudgetShowHiddenCategories] == true
  }

  // Shared with the budget, as upstream's budget.showHiddenCategories
  fun toggleHiddenCategories() = localPreferences.update { metadata ->
    metadata.set(BudgetShowHiddenCategories, metadata[BudgetShowHiddenCategories] != true)
  }

  // upstream's sync-transfer-date synced pref, off unless set to "true"
  fun observeSyncTransferDate(): Flow<Boolean> =
    preferencesDao.observe(SyncTransferDate).map { it == "true" }

  suspend fun setSyncTransferDate(enabled: Boolean) {
    budgetSync(localChange(PREFERENCES, SyncTransferDate.key, "value", enabled.toString()))
  }
}

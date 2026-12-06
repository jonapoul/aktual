package aktual.budget.navrail.vm

import aktual.api.client.BudgetSyncApi
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.localChange
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.core.model.BudgetServer
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.update

@Inject
internal class BudgetRenamer(
  private val localPreferences: BudgetLocalPreferences,
  private val server: BudgetServer,
  private val syncApi: BudgetSyncApi,
  private val sync: BudgetSync,
) {
  suspend fun rename(name: String) {
    // The server keeps its own copy of the name for the budget list, see saveMetadataPrefs in
    // packages/loot-core/src/server/preferences/app.ts
    val cloudFileId = localPreferences[CloudFileId]
    if (server is Remote && cloudFileId != null) {
      syncApi.renameBudget(cloudFileId, name)
    }
    localPreferences.update { metadata -> metadata.set(BudgetName, name) }
    sync(budgetNameChange(name))
  }

  // Like savePrefs in packages/loot-core/src/server/prefs.ts
  private fun budgetNameChange(name: String) =
    localChange(
      dataset = "prefs",
      row = BudgetName.name,
      column = "value",
      value = name,
    )
}

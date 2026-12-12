package aktual.budget.list.vm

import aktual.api.client.SyncApi
import aktual.api.model.sync.DeleteUserFileRequest
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.directoryId
import aktual.budget.utils.BudgetFiles
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.runSuspendCatching
import aktual.log
import aktual.prefs.AppPreferences
import aktual.prefs.delete
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext

@Inject
internal class BudgetDeleter(
  private val token: Token,
  private val server: ServerUrl,
  private val preferences: AppPreferences,
  private val files: BudgetFiles,
  private val contexts: CoroutineContexts,
  private val syncApi: SyncApi,
) {
  // Deletes the downloaded copy, and the server's. A failure on the server is only logged
  suspend fun deleteRemote(budget: Budget.Cloud) {
    val id = budget.directoryId
    with(files) {
      val budgetDir = directory(id, server)
      withContext(contexts.io) { fileSystem.deleteRecursively(budgetDir) }
    }
    clearLastOpenedIfMatches(id)

    runSuspendCatching {
      val request = DeleteUserFileRequest(budget.cloudFileId, token)
      syncApi.delete(request)
    }
      .onFailure { e -> log.e(e) { "Failed deleting $id" } }
    log.i { "Successfully deleted $id" }
  }

  suspend fun deleteLocal(id: BudgetId) {
    with(files) {
      val budgetDir = directory(id, server)
      if (fileSystem.exists(budgetDir)) {
        withContext(contexts.io) { fileSystem.deleteRecursively(budgetDir) }
      }
      log.d(TAG) { "Successfully deleted $budgetDir" }
    }
    clearLastOpenedIfMatches(id)
  }

  private suspend fun clearLastOpenedIfMatches(id: BudgetId) {
    if (preferences.lastOpenedBudgetId.get() == id) {
      preferences.lastOpenedBudgetId.delete()
    }
  }

  private companion object {
    const val TAG = "BudgetDeleter"
  }
}

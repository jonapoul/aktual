package aktual.budget.sync.vm

import aktual.api.model.sync.UserFile
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.DbMetadataKey.Companion.IsLocalOnly
import aktual.budget.model.DbMetadataKey.Companion.LastUploaded
import aktual.budget.utils.BudgetImporter
import aktual.budget.utils.ImportResult
import aktual.core.model.ServerUrl
import aktual.core.utils.Calendar
import aktual.di.RunLevelController
import aktual.log
import dev.zacsweers.metro.Inject
import okio.Path

@Inject
internal class DownloadedBudgetImporter(
  private val importer: BudgetImporter,
  private val serverUrl: ServerUrl,
  private val calendar: Calendar,
  private val runLevelController: RunLevelController,
) {
  // Imports the decrypted zip and opens the budget
  suspend fun import(budgetId: BudgetId, path: Path, userFile: UserFile): ImportResult {
    // The stored file on the server might be out-of-date with a few keys
    val result =
      importer(userFile.fileId, path, serverUrl) { meta ->
        // The choice to stay on a device isn't taken over from the one the copy was made on
        // (actualbudget/actual#9976)
        (meta - IsLocalOnly)
          .set(CloudFileId, userFile.fileId)
          .set(GroupId, userFile.groupId)
          .set(LastUploaded, calendar.today())
          .set(EncryptKeyId, userFile.encryptMeta?.keyId?.value)
      }
    log.i { "importResult=$result" }

    if (result is Success) {
      runLevelController.onBudget(budgetId, result.meta)
      log.i { "Built new budget component from $budgetId" }
    }
    return result
  }
}

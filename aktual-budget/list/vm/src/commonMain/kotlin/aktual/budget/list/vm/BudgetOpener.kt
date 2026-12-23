package aktual.budget.list.vm

import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.directoryId
import aktual.budget.utils.BudgetCreator
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetSetup
import aktual.budget.utils.UploadResult
import aktual.core.model.ServerUrl
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.UuidGenerator
import aktual.di.RunLevelController
import aktual.log
import dev.zacsweers.metro.Inject
import kotlin.jvm.JvmInline
import kotlinx.coroutines.withContext
import okio.Source

@Inject
internal class BudgetOpener(
  private val server: ServerUrl,
  private val files: BudgetFiles,
  private val contexts: CoroutineContexts,
  private val runLevels: RunLevelController,
  private val zipImporter: ZipBudgetImporter,
  private val budgetCreator: BudgetCreator,
  private val uuids: UuidGenerator,
) {
  // Opens an already downloaded budget, which syncs any changes since last time. False if it
  // needs downloading first
  suspend fun openLocally(budget: Budget): Boolean {
    val id = budget.directoryId
    val metadata =
      budget
        .takeIf { it.canOpenLocally() }
        ?.let { withContext(contexts.io) { files.readMetadata(id, server) } } ?: return false
    runLevels.onBudget(id, metadata)
    return true
  }

  // Imports a zip in Actual's export format as a new local budget, and opens it if that worked
  suspend fun importZip(open: () -> Source): ZipImport {
    val import = zipImporter.import(open)
    log.i { "importZip ${import.id}: ${import.result}" }
    val result = import.result
    if (result is Success) runLevels.onBudget(import.id, result.meta)
    return import
  }

  suspend fun create(setup: BudgetSetup): CreateResult {
    val name = setup.name.trim()
    val id = budgetIdFromName(name, uuids())
    val metadata = budgetCreator(id, setup.copy(name = name))
    log.i { "createBudget $id isLocalOnly=${setup.isLocalOnly}: $metadata" }
    if (metadata == null) return Failed

    val graph = runLevels.onBudget(id, metadata)
    val result =
      if (setup.isLocalOnly) {
        UploadResult.Success
      } else {
        graph.uploader.upload(isStartingToSync = false)
      }
    log.i { "Upload $id: $result" }
    return if (result is Failure) {
      CreateResult.UploadFailed(id, result)
    } else {
      CreateResult.Created(id)
    }
  }

  // Encrypted budgets without a stored key go through the full sync so the user gets asked for it.
  // Local-only budgets are already decrypted on disk, so they never need the key
  private fun Budget.canOpenLocally(): Boolean =
    when (this) {
      is Local -> true
      is Synced,
      is Unknown -> encryptKeyId == null || hasKey
      is Remote,
      is Detached,
      is Broken -> false
    }
}

internal sealed interface CreateResult {
  data object Failed : CreateResult

  @JvmInline value class Created(val id: BudgetId) : CreateResult

  // It stays on this device, like upstream, but the user should know before it opens
  data class UploadFailed(val id: BudgetId, val failure: UploadResult.Failure) : CreateResult
}

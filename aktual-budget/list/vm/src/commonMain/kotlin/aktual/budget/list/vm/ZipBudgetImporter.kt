package aktual.budget.list.vm

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.DbMetadataKey.Companion.Id
import aktual.budget.model.DbMetadataKey.Companion.IsLocalOnly
import aktual.budget.model.DbMetadataKey.Companion.LastUploaded
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetImporter
import aktual.budget.utils.ImportResult
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.UuidGenerator
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.log
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext
import okio.Path
import okio.Source
import okio.use

/** Imports a zip in Actual's export format as a new local budget. */
@Inject
internal class ZipBudgetImporter(
  private val importer: BudgetImporter,
  private val files: BudgetFiles,
  private val uuids: UuidGenerator,
  private val contexts: CoroutineContexts,
) {
  suspend fun import(open: () -> Source): ZipImport {
    val id = uuids { BudgetId(it) }
    val zip = files.tmp(mkdirs = true) / "$id-import.zip"
    // A real finally, so the copied zip is deleted on cancellation too
    val result =
      try {
        runSuspendCatching { import(id, zip, open) }
          .getOrElse { e ->
            log.e(e) { "Failed reading import file" }
            ImportResult.OtherFailure(e.requireMessage())
          }
      } finally {
        files.fileSystem.delete(zip, mustExist = false)
      }
    return ZipImport(id, result)
  }

  private suspend fun import(id: BudgetId, zip: Path, open: () -> Source): ImportResult {
    withContext(contexts.io) {
      open().use { source -> files.fileSystem.write(zip) { writeAll(source) } }
    }
    return importer(id, zip, server = null) { meta -> meta.set(Id, id.value) - CLEARED_KEYS }
  }

  private companion object {
    // An imported budget isn't on the server until it's uploaded. IsLocalOnly was the choice of the
    // device it was exported from
    val CLEARED_KEYS = listOf(CloudFileId, GroupId, LastUploaded, EncryptKeyId, IsLocalOnly)
  }
}

internal data class ZipImport(val id: BudgetId, val result: ImportResult)

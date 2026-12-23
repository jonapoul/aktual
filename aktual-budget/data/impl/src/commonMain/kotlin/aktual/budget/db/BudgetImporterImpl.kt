package aktual.budget.db

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetImporter
import aktual.budget.utils.ImportResult
import aktual.core.model.AktualJson
import aktual.core.model.ServerUrl
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okio.FileNotFoundException
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.openZip
import okio.use

/** Adapted from packages/loot-core/src/server/cloud-storage.ts importBuffer() */
@Inject
@ContributesBinding(AppScope::class)
class BudgetImporterImpl
internal constructor(
  private val contexts: CoroutineContexts,
  private val files: BudgetFiles,
) : BudgetImporter {
  private val fileSystem = files.fileSystem

  override suspend fun invoke(
    id: BudgetId,
    zipPath: Path,
    server: ServerUrl?,
    updateMetadata: (DbMetadata) -> DbMetadata,
  ): ImportResult {
    val result = runSuspendCatching {
      withContext(contexts.io) { importImpl(id, zipPath, server, updateMetadata) }
    }
      .getOrElse { e ->
        log.e(e) { "Unexpected failure importing $id from $zipPath" }
        ImportResult.OtherFailure(e.requireMessage())
      }

    if (result is Failure) {
      fileSystem.deleteRecursively(files.directory(id, server))
    }

    return result
  }

  private fun importImpl(
    id: BudgetId,
    zipPath: Path,
    server: ServerUrl?,
    updateMetadata: (DbMetadata) -> DbMetadata,
  ): ImportResult {
    val zip =
      try {
        fileSystem.openZip(zipPath)
      } catch (e: FileNotFoundException) {
        throw e
      } catch (e: IOException) {
        log.e(e) { "Not a zip file: $zipPath" }
        return NotZipFile
      }

    return importFrom(zip, id, server, updateMetadata)
  }

  private fun importFrom(
    zip: FileSystem,
    id: BudgetId,
    server: ServerUrl?,
    updateMetadata: (DbMetadata) -> DbMetadata,
  ): ImportResult {
    val names = zip.listRecursively(ZIP_ROOT).map { it.relativeTo(ZIP_ROOT).toString() }.toList()
    val dir = sharedDirectory(names) ?: return InvalidZipFile

    val metaJson = zip.read(ZIP_ROOT / (dir + METADATA_ENTRY)) { readUtf8() }
    val meta =
      try {
        AktualJson.decodeFromString(DbMetadata.serializer(), metaJson)
      } catch (e: SerializationException) {
        log.e(e) { "Failed deserializing DbMetadata: '$metaJson'" }
        return InvalidMetaFile
      }

    if (server != null) files.createInServer(id, server)
    val dbPath = files.database(id, server, mkdirs = true)
    fileSystem.delete(dbPath, mustExist = false)
    fileSystem.write(dbPath) {
      zip.source(ZIP_ROOT / (dir + DB_ENTRY)).use { writeAll(it) }
    }

    val newMeta = updateMetadata(meta)
    files.writeMetadata(id, server, newMeta)
    return ImportResult.Success(newMeta)
  }

  // Both files must come from the same directory: prefer the root, otherwise there must be exactly
  // one directory holding both
  private fun sharedDirectory(names: List<String>): String? {
    val dbDirs =
      names
        .filter { it == DB_ENTRY || it.endsWith("/$DB_ENTRY") }
        .map { it.dropLast(DB_ENTRY.length) }
    val metaDirs =
      names
        .filter { it == METADATA_ENTRY || it.endsWith("/$METADATA_ENTRY") }
        .map { it.dropLast(METADATA_ENTRY.length) }
        .toSet()
    val shared = dbDirs.filter { it in metaDirs }
    return when {
      "" in shared -> ""
      shared.size == 1 -> shared.single()
      else -> null
    }
  }

  private companion object {
    val ZIP_ROOT = "/".toPath()
  }
}

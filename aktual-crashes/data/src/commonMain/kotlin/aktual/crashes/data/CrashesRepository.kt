package aktual.crashes.data

import aktual.core.model.CrashFile
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.TimeZoneProvider
import aktual.di.AppScope
import aktual.logging.CrashReport
import aktual.logging.CrashReportFormat
import aktual.logging.LogStorage
import aktual.logging.crashDirectory
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path

interface CrashesRepository {
  suspend fun reports(): List<CrashReport>

  suspend fun report(file: CrashFile): CrashReport?

  suspend fun read(file: CrashFile): String?

  suspend fun delete(file: CrashFile)

  suspend fun deleteAll()
}

@ContributesBinding(AppScope::class)
class CrashesRepositoryImpl
internal constructor(
  private val storage: LogStorage,
  private val fileSystem: FileSystem,
  private val contexts: CoroutineContexts,
  private val timeZones: TimeZoneProvider,
) : CrashesRepository {
  override suspend fun reports(): List<CrashReport> =
    withContext(contexts.io) {
      val dir = storage.crashDirectory()
      if (!fileSystem.exists(dir)) return@withContext emptyList()
      fileSystem
        .list(dir)
        .asSequence()
        .filter { CrashReportFormat.isCrashFile(it.name) }
        .mapNotNull { path -> readReport(path) }
        .sortedByDescending { it.time }
        .toList()
    }

  override suspend fun report(file: CrashFile): CrashReport? =
    withContext(contexts.io) { readReport(path(file)) }

  override suspend fun read(file: CrashFile): String? =
    withContext(contexts.io) {
      readText(path(file))
    }

  override suspend fun delete(file: CrashFile) =
    withContext(contexts.io) { fileSystem.delete(path(file), mustExist = false) }

  override suspend fun deleteAll() =
    withContext(contexts.io) {
      val dir = storage.crashDirectory()
      if (!fileSystem.exists(dir)) return@withContext
      fileSystem
        .list(dir)
        .filter { CrashReportFormat.isCrashFile(it.name) }
        .forEach(fileSystem::delete)
    }

  private fun path(file: CrashFile): Path {
    require(CrashReportFormat.isCrashFile(file.name)) { "Not a crash report: $file" }
    return storage.crashDirectory() / file.name
  }

  private fun readReport(path: Path): CrashReport? {
    val text = readText(path) ?: return null
    return CrashReportFormat.parse(CrashFile(path.name), text, timeZones.get())
  }

  // The file can be pruned or unreadable, so skip it rather than failing the whole list
  private fun readText(path: Path): String? =
    try {
      fileSystem.read(path) { readUtf8() }
    } catch (_: IOException) {
      null
    }
}

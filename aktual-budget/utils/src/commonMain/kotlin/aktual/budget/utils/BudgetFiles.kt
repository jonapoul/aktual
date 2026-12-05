package aktual.budget.utils

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.LocalBudget
import aktual.core.model.ServerUrl
import aktual.di.Closeable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.buffer

/**
 * Budgets downloaded from a server live in that server's folder, so other servers never see them.
 * Local-only budgets, the demo and budgets from before the split live in the shared folder, which
 * every server sees. Lookups taking a server check its folder first, then the shared one.
 */
class BudgetFiles(val fileSystem: FileSystem, val directoryPath: Path) : Closeable {
  override fun close() {
    val tmpDir = tmp(mkdirs = false)
    fileSystem.deleteRecursively(tmpDir)
  }

  fun serverDirectory(server: ServerUrl): Path = directoryPath / SERVERS_DIR / server.folderName()

  fun directory(id: BudgetId, server: ServerUrl?, mkdirs: Boolean = false): Path {
    val inServer = server?.let { serverDirectory(it) / id.value }
    val path =
      if (inServer != null && fileSystem.exists(inServer)) inServer else directoryPath / id.value
    if (mkdirs) fileSystem.createDirectories(path)
    return path
  }

  /** Creates [id]'s directory in [server]'s folder, so later lookups with [server] find it. */
  fun createInServer(id: BudgetId, server: ServerUrl): Path =
    (serverDirectory(server) / id.value).also { fileSystem.createDirectories(it) }

  /**
   * Moves [id] from the shared folder into [server]'s folder. Does nothing if it isn't in the
   * shared folder or the server already has a copy. Returns whether it moved.
   */
  fun moveToServer(id: BudgetId, server: ServerUrl): Boolean {
    val source = directoryPath / id.value
    val target = serverDirectory(server) / id.value
    if (!fileSystem.exists(source) || fileSystem.exists(target)) return false
    fileSystem.createDirectories(serverDirectory(server))
    fileSystem.atomicMove(source, target)
    return true
  }

  fun tmp(mkdirs: Boolean = false): Path =
    (directoryPath / "tmp").also { if (mkdirs) fileSystem.createDirectories(it) }

  fun database(id: BudgetId, server: ServerUrl?, mkdirs: Boolean = false): Path =
    directory(id, server, mkdirs) / "db.sqlite"

  fun metadata(id: BudgetId, server: ServerUrl?, mkdirs: Boolean = false): Path =
    directory(id, server, mkdirs) / "metadata.json"

  fun encryptedZip(id: BudgetId, mkdirs: Boolean = false): Path = tmp(mkdirs) / "$id-encrypted.zip"

  fun decryptedZip(id: BudgetId, mkdirs: Boolean = false): Path = tmp(mkdirs) / "$id-decrypted.zip"

  fun exportDatabase(id: BudgetId, mkdirs: Boolean = false): Path =
    tmp(mkdirs) / "$id-export.sqlite"

  fun exportZip(id: BudgetId, mkdirs: Boolean = false): Path = tmp(mkdirs) / "$id-export.zip"

  fun writeMetadata(id: BudgetId, server: ServerUrl?, metadata: DbMetadata) {
    val path = metadata(id, server, mkdirs = true)
    val json = Json.encodeToString(DbMetadata.serializer(), metadata)
    fileSystem.sink(path).buffer().use { sink -> sink.writeUtf8(json) }
  }

  fun readMetadata(id: BudgetId, server: ServerUrl?): DbMetadata? =
    readMetadataAt(directory(id, server))

  /** Budgets in the shared folder and [server]'s folder. */
  fun listLocal(server: ServerUrl?): List<LocalBudget> {
    val shared = listBudgetDirs(directoryPath)
    val inServer = server?.let { listBudgetDirs(serverDirectory(it)) }.orEmpty()
    val serverIds = inServer.mapTo(mutableSetOf()) { it.name }
    return (inServer + shared.filter { it.name !in serverIds }).map { dir ->
      LocalBudget(id = BudgetId(dir.name), metadata = readMetadataAt(dir))
    }
  }

  /** Every budget directory on the device, whichever server it belongs to. */
  fun listAllDirectories(): List<Path> {
    val serversDir = directoryPath / SERVERS_DIR
    val servers =
      if (fileSystem.exists(serversDir)) fileSystem.list(serversDir).filter(::isDirectory)
      else emptyList()
    return listBudgetDirs(directoryPath) + servers.flatMap(::listBudgetDirs)
  }

  fun readMetadataAt(directory: Path): DbMetadata? {
    val path = directory / "metadata.json"
    if (!fileSystem.exists(path)) return null
    val json = fileSystem.source(path).buffer().use { source -> source.readUtf8() }
    return Json.decodeFromString(DbMetadata.serializer(), json)
  }

  private fun listBudgetDirs(parent: Path): List<Path> {
    if (!fileSystem.exists(parent)) return emptyList()
    return fileSystem.list(parent).filter { it.name !in HIDDEN_DIRS && isDirectory(it) }
  }

  private fun isDirectory(path: Path): Boolean = fileSystem.metadataOrNull(path)?.isDirectory == true

  private fun ServerUrl.folderName(): String =
    "$protocol-$baseUrl".lowercase().replace(UNSAFE_CHARS, "_")

  private companion object {
    const val SERVERS_DIR = "servers"
    val HIDDEN_DIRS = setOf("tmp", SERVERS_DIR, BudgetId.Demo.value)
    val UNSAFE_CHARS = Regex("[^a-z0-9.-]")
  }
}

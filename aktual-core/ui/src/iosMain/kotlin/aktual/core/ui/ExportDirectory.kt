package aktual.core.ui

import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM

/** Where exports are written before iOS copies them to wherever the user picks. */
internal class ExportDirectory(
  private val fileSystem: FileSystem = SYSTEM,
  private val directory: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "exports",
) {
  @Throws(IOException::class)
  fun write(file: ExportFile): Path {
    // Exports can hold budgets or server details, so don't leave old ones lying around
    fileSystem.deleteRecursively(directory)
    fileSystem.createDirectories(directory)
    val path = directory / file.fileName
    fileSystem.write(path) { file.write(this) }
    return path
  }
}

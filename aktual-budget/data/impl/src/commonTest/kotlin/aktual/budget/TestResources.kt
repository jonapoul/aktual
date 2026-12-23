package aktual.budget

import aktual.test.RESOURCES_DIR
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

internal fun resourcePath(name: String): Path = RESOURCES_DIR.toPath() / name

internal fun readResource(name: String): String =
  FileSystem.SYSTEM.read(resourcePath(name)) { readUtf8() }

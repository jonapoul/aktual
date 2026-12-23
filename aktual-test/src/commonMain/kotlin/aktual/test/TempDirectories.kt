package aktual.test

import kotlin.uuid.Uuid
import okio.FileSystem
import okio.Path

fun createTempDirectory(): Path =
  FileSystem.SYSTEM_TEMPORARY_DIRECTORY.resolve("aktual-${Uuid.random()}")
    .also(FileSystem.SYSTEM::createDirectories)

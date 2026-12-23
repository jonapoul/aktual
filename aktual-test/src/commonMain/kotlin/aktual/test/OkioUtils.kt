package aktual.test

import okio.FileSystem
import okio.Path
import okio.Sink
import okio.Source
import okio.buffer
import okio.use

fun Source.readBytes() = buffer().use { it.readByteArray() }

fun Source.copyTo(sink: Sink) =
  buffer().use { source -> sink.buffer().use { buffer -> buffer.writeAll(source) } }

fun Source.copyTo(path: Path, fileSystem: FileSystem) = copyTo(fileSystem.sink(path))

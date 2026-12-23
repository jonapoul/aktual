package aktual.about.data

import aktual.about.model.LogFile
import aktual.core.model.bytes
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.TimeZoneProvider
import aktual.di.AppScope
import aktual.logging.LogFileFormat
import aktual.logging.LogLine
import aktual.logging.LogStorage
import dev.zacsweers.metro.ContributesBinding
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.todayIn
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use

interface LogsRepository {
  fun today(): LocalDate

  suspend fun files(): List<LogFile>

  suspend fun dates(): List<LocalDate>

  // Emits every line in the date's file, then again whenever it grows. Only today's file grows
  fun watch(date: LocalDate): Flow<List<LogLine>>

  suspend fun read(dates: Collection<LocalDate>): String

  suspend fun deleteAll()

  suspend fun delete(date: LocalDate)
}

@ContributesBinding(AppScope::class)
class LogsRepositoryImpl
internal constructor(
  private val storage: LogStorage,
  private val fileSystem: FileSystem,
  private val contexts: CoroutineContexts,
  private val clock: Clock,
  private val timeZones: TimeZoneProvider,
) : LogsRepository {
  override fun today(): LocalDate = clock.todayIn(timeZones.get())

  override suspend fun files(): List<LogFile> =
    withContext(contexts.io) {
      val dir = storage.directory()
      if (!fileSystem.exists(dir)) return@withContext emptyList()

      fileSystem
        .list(dir)
        .mapNotNull { path ->
          val date = LogFileFormat.parseFileName(path.name) ?: return@mapNotNull null
          async {
            val size = fileSystem.metadataOrNull(path)?.size ?: 0L
            LogFile(date, size.bytes, errorCount(path))
          }
        }
        .awaitAll()
        .sortedByDescending { it.date }
    }

  override suspend fun dates(): List<LocalDate> =
    withContext(contexts.io) {
      val dir = storage.directory()
      if (!fileSystem.exists(dir)) return@withContext emptyList()
      fileSystem.list(dir).mapNotNull { LogFileFormat.parseFileName(it.name) }.sortedDescending()
    }

  override fun watch(date: LocalDate): Flow<List<LogLine>> = flow {
    val path = path(date)
    val lines = mutableListOf<LogLine>()
    var offset = 0L
    var first = true

    do {
      val size = fileSystem.metadataOrNull(path)?.size ?: 0L
      if (size < offset) {
        lines.clear()
        offset = 0L
      }
      if (size > offset || first) {
        val [text, read] = readFrom(path, offset)
        // Nothing new until the logger finishes its current line
        if (read > 0 || first) {
          offset += read
          lines += LogFileFormat.parse(text)
          emit(lines.toList())
        }
        first = false
      }
      val isToday = date == today()
      if (isToday) delay(POLL_INTERVAL)
    } while (isToday)
  }
    .flowOn(contexts.io)

  override suspend fun read(dates: Collection<LocalDate>): String =
    withContext(contexts.io) {
      dates.sortedDescending().joinToString(separator = "\n") { date ->
        val path = path(date)
        val text = if (fileSystem.exists(path)) fileSystem.read(path) { readUtf8() } else ""
        "==== ${path.name} ====\n$text"
      }
    }

  override suspend fun deleteAll() =
    withContext(contexts.io) {
      val dir = storage.directory()
      if (!fileSystem.exists(dir)) return@withContext
      fileSystem.list(dir).filter { LogFileFormat.isLogFile(it.name) }.forEach(fileSystem::delete)
    }

  override suspend fun delete(date: LocalDate) =
    withContext(contexts.io) { fileSystem.delete(path(date), mustExist = false) }

  private fun path(date: LocalDate): Path = storage.directory() / LogFileFormat.fileName(date)

  // Only reads up to the last full line, in case the logger is part way through writing one
  private fun readFrom(path: Path, offset: Long): Pair<String, Long> {
    if (!fileSystem.exists(path)) return "" to 0L
    val bytes =
      try {
        fileSystem.source(path).buffer().use { source ->
          source.skip(offset)
          source.readByteString()
        }
      } catch (_: IOException) {
        // Deleted or truncated since the size check, so pick it up on the next poll
        return "" to 0L
      }
    val end = bytes.lastIndexOf(NEWLINE) + 1
    return bytes.substring(0, end).utf8() to end.toLong()
  }

  private fun errorCount(path: Path): Int =
    fileSystem.read(path) {
      generateSequence { readUtf8Line() }
        .count { line -> ERROR_MARKERS.any { line.startsWith(it, startIndex = TIMESTAMP_LENGTH) } }
    }

  private companion object {
    val POLL_INTERVAL = 1.seconds
    const val TIMESTAMP_LENGTH = 23
    val NEWLINE = "\n".encodeUtf8()
    val ERROR_MARKERS = listOf(" / E / ", " / A / ")
  }
}

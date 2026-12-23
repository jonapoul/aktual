package aktual.logging

import aktual.core.utils.TimeZoneProvider
import aktual.log
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.toLocalDateTime
import okio.FileSystem
import okio.Path

// Writes a report file for each crash. Each platform's CrashReporter calls it
class CrashReportWriter(
  storage: LogStorage,
  private val version: String,
  private val platform: String,
  private val clock: Clock = Clock.System,
  private val timeZone: TimeZoneProvider = Default,
  private val fileSystem: FileSystem = SYSTEM,
) {
  private val directory = storage.crashDirectory()

  fun write(threadName: String, throwable: Throwable): Path {
    val now = clock.now()
    val file = CrashReportFormat.file(now)
    val report =
      CrashReport(
        file = file,
        time = now.toLocalDateTime(timeZone.get()),
        version = version,
        platform = platform,
        thread = threadName,
        stackTrace = throwable.stackTraceToString(),
      )
    fileSystem.createDirectories(directory)
    val path = directory / file.name
    fileSystem.write(path) { writeUtf8(CrashReportFormat.format(report)) }
    return path
  }

  // Drops reports older than MAX_AGE, and the oldest ones past MAX_COUNT
  fun prune() {
    try {
      if (fileSystem.exists(directory)) {
        val cutoff = clock.now() - MAX_AGE
        fileSystem
          .list(directory)
          .asSequence()
          .mapNotNull { path ->
            CrashReportFormat.parseFileName(path.name)?.let { time -> path to time }
          }
          .sortedByDescending { [_, time] -> time }
          .filterIndexed { index, [_, time] -> index >= MAX_COUNT || time < cutoff }
          .forEach { [path, _] -> fileSystem.delete(path) }
      }
    } catch (e: Exception) {
      log.w(TAG, e) { "Failed pruning crash reports" }
    }
  }

  companion object {
    val MAX_AGE = 30.days
    const val MAX_COUNT = 50
    private const val TAG = "CrashReportWriter"
  }
}

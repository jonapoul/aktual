package aktual.logging

import aktual.log
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

// Writes a report file for each uncaught exception, then hands over to the previous handler so the
// app still crashes as normal
class CrashReporter(private val writer: CrashReportWriter) : Thread.UncaughtExceptionHandler {
  private var previous: Thread.UncaughtExceptionHandler? = null
  private val lastReported = AtomicReference<Throwable?>(null)

  fun install() {
    previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler(this)
    thread(name = "CrashReporter", isDaemon = true) { writer.prune() }
  }

  override fun uncaughtException(thread: Thread, throwable: Throwable) {
    // Some handlers further down the chain pass the same crash back to the default handler
    if (lastReported.getAndSet(throwable) !== throwable) {
      try {
        log.wtf(TAG, throwable) { "Uncaught exception on ${thread.name}" }
        writer.write(thread.name, throwable)
      } catch (_: Exception) {
        // Nothing more we can do
      }
    }
    previous?.uncaughtException(thread, throwable)
  }

  private companion object {
    const val TAG = "CrashReporter"
  }
}

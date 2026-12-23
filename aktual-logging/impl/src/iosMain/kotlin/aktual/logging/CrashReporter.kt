package aktual.logging

import aktual.log
import kotlin.experimental.ExperimentalNativeApi
import platform.Foundation.NSThread

// Writes a report file for each uncaught Kotlin exception, then crashes as normal. Crashes in Swift
// or system code never reach it
@OptIn(ExperimentalNativeApi::class)
class CrashReporter(private val writer: CrashReportWriter) {
  fun install() {
    setUnhandledExceptionHook { throwable ->
      try {
        val thread = threadName()
        log.wtf(TAG, throwable) { "Uncaught exception on $thread" }
        writer.write(thread, throwable)
      } catch (_: Exception) {
        // Nothing more we can do
      }
      // Coroutines carry on after the hook returns
      terminateWithUnhandledException(throwable)
    }
    NSThread.detachNewThreadWithBlock { writer.prune() }
  }

  private fun threadName(): String {
    val thread = NSThread.currentThread
    val name = thread.name.orEmpty()
    return if (thread.isMainThread) "main" else name.ifEmpty { "background" }
  }

  private companion object {
    const val TAG = "CrashReporter"
  }
}

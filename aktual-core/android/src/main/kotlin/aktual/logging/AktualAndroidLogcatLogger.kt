package aktual.logging

import android.util.Log

class AktualAndroidLogcatLogger(override val minPriority: LogPriority) : MinPriorityLogger {
  override fun log(priority: LogPriority, tag: String, message: String) {
    val prefixed = "ACTUAL: $message"
    if (prefixed.length < MAX_LENGTH) {
      print(priority, tag, prefixed)
    } else {
      prefixed.lineSequence().forEach { line ->
        line.chunked(MAX_LENGTH).ifEmpty { listOf("") }.forEach { print(priority, tag, it) }
      }
    }
  }

  private fun print(priority: LogPriority, tag: String, message: String) {
    when (priority) {
      VERBOSE -> Log.v(tag, message)
      DEBUG -> Log.d(tag, message)
      INFO -> Log.i(tag, message)
      WARN -> Log.w(tag, message)
      ERROR -> Log.e(tag, message)
      ASSERT -> Log.wtf(tag, message)
    }
  }

  private companion object {
    // Logcat cuts off anything much longer than this
    const val MAX_LENGTH = 4000
  }
}

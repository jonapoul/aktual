package aktual

import aktual.logging.LogPriority
import aktual.logging.LogSink
import assertk.assertThat
import assertk.assertions.isEqualTo

internal class TestLogSink : LogSink {
  val logs = mutableListOf<Log>()
  val latestLog: Log?
    get() = logs.lastOrNull()

  var latestPriority: LogPriority? = null
  var shouldLog = true

  data class Log(val priority: LogPriority, val tag: String, val message: String)

  override fun isLoggable(priority: LogPriority, tag: String): Boolean {
    latestPriority = priority
    return shouldLog
  }

  override fun log(priority: LogPriority, tag: String, message: String) {
    logs += Log(priority, tag, message)
  }

  fun assertLatest(priority: LogPriority, tag: String, message: String) =
    assertThat(latestLog).isEqualTo(Log(priority, tag, message))
}

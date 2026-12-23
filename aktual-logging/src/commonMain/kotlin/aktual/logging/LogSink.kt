package aktual.logging

/** Somewhere to write logs. Add it to [LogSinks] to receive everything logged by `aktual.log`. */
interface LogSink {
  fun isLoggable(priority: LogPriority, tag: String): Boolean = true

  fun log(priority: LogPriority, tag: String, message: String)
}

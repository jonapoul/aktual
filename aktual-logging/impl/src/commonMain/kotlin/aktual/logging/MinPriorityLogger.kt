package aktual.logging

interface MinPriorityLogger : LogSink {
  val minPriority: LogPriority

  override fun isLoggable(priority: LogPriority, tag: String) = priority >= minPriority
}

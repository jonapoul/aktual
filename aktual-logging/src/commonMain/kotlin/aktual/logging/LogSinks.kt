package aktual.logging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Every installed [LogSink]. Nothing is logged until one is added. */
object LogSinks {
  // Any thread can log while another changes the sinks
  private val sinks = MutableStateFlow(emptyList<LogSink>())

  fun add(sink: LogSink) = sinks.update { it + sink }

  fun remove(sink: LogSink) = sinks.update { it - sink }

  fun clear() = sinks.update { emptyList() }

  @PublishedApi
  internal fun loggable(priority: LogPriority, tag: String): List<LogSink> =
    sinks.value.filter { it.isLoggable(priority, tag) }
}

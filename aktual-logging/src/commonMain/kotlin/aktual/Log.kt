@file:Suppress("ClassName", "MatchingDeclarationName")

package aktual

import aktual.logging.LogPriority
import aktual.logging.LogSinks
import aktual.logging.outerClassName

object log {
  context(subject: Any)
  inline fun v(tag: String? = null, t: Throwable? = null, message: () -> String) =
    writeFrom(VERBOSE, tag, t, message)

  context(subject: Any)
  inline fun d(tag: String? = null, t: Throwable? = null, message: () -> String) =
    writeFrom(DEBUG, tag, t, message)

  context(subject: Any)
  inline fun i(tag: String? = null, t: Throwable? = null, message: () -> String) =
    writeFrom(INFO, tag, t, message)

  context(subject: Any)
  inline fun w(tag: String? = null, t: Throwable? = null, message: () -> String) =
    writeFrom(WARN, tag, t, message)

  context(subject: Any)
  inline fun e(tag: String? = null, t: Throwable? = null, message: () -> String) =
    writeFrom(ERROR, tag, t, message)

  context(subject: Any)
  inline fun wtf(tag: String? = null, t: Throwable? = null, message: () -> String) =
    writeFrom(ASSERT, tag, t, message)

  context(subject: Any)
  inline fun v(t: Throwable? = null, message: () -> String) =
    writeFrom(VERBOSE, tag = null, t, message)

  context(subject: Any)
  inline fun d(t: Throwable? = null, message: () -> String) =
    writeFrom(DEBUG, tag = null, t, message)

  context(subject: Any)
  inline fun i(t: Throwable? = null, message: () -> String) =
    writeFrom(INFO, tag = null, t, message)

  context(subject: Any)
  inline fun w(t: Throwable? = null, message: () -> String) =
    writeFrom(WARN, tag = null, t, message)

  context(subject: Any)
  inline fun e(t: Throwable? = null, message: () -> String) =
    writeFrom(ERROR, tag = null, t, message)

  context(subject: Any)
  inline fun wtf(t: Throwable? = null, message: () -> String) =
    writeFrom(ASSERT, tag = null, t, message)

  inline fun v(tag: String, t: Throwable? = null, message: () -> String) =
    write(VERBOSE, tag, t, message)

  inline fun d(tag: String, t: Throwable? = null, message: () -> String) =
    write(DEBUG, tag, t, message)

  inline fun i(tag: String, t: Throwable? = null, message: () -> String) =
    write(INFO, tag, t, message)

  inline fun w(tag: String, t: Throwable? = null, message: () -> String) =
    write(WARN, tag, t, message)

  inline fun e(tag: String, t: Throwable? = null, message: () -> String) =
    write(ERROR, tag, t, message)

  inline fun wtf(tag: String, t: Throwable? = null, message: () -> String) =
    write(ASSERT, tag, t, message)

  context(subject: Any)
  @PublishedApi
  internal inline fun writeFrom(
    priority: LogPriority,
    tag: String?,
    t: Throwable?,
    message: () -> String,
  ) = write(priority, tag ?: subject.outerClassName(), t, message)

  @PublishedApi
  internal inline fun write(
    priority: LogPriority,
    tag: String,
    t: Throwable?,
    message: () -> String,
  ) {
    val sinks = LogSinks.loggable(priority, tag)
    if (sinks.isEmpty()) return
    val text = message()
    sinks.forEach { it.log(priority, tag, text) }
    if (t != null) {
      val stackTrace = t.stackTraceToString()
      sinks.forEach { it.log(priority, tag, stackTrace) }
    }
  }
}

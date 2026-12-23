@file:Suppress("RethrowCaughtException", "ForbiddenMethodCall", "BooleanPropertyNaming")

package aktual.test

import aktual.logging.LogPriority
import aktual.logging.LogSink
import aktual.logging.LogSinks
import app.cash.burst.TestFunction
import app.cash.burst.TestInterceptor
import app.cash.burst.coroutines.CoroutineTestFunction
import app.cash.burst.coroutines.CoroutineTestInterceptor
import kotlinx.coroutines.CancellationException

class LogcatInterceptor(
  override val minPriority: LogPriority = VERBOSE,
  override val onlyPrintOnFailure: Boolean = true,
) : ILogcatInterceptor, TestInterceptor {
  override val logMessages = arrayListOf<String>()

  override fun intercept(testFunction: TestFunction) {
    try {
      LogSinks.add(this)
      testFunction()
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      if (onlyPrintOnFailure) {
        println("---- Captured logcat output ----")
        logMessages.forEach(::println)
        println("---- End captured logcat output ----")
      }
      throw t
    } finally {
      LogSinks.remove(this)
      logMessages.clear()
    }
  }
}

class CoLogcatInterceptor(
  override val minPriority: LogPriority = VERBOSE,
  override val onlyPrintOnFailure: Boolean = true,
) : ILogcatInterceptor, CoroutineTestInterceptor {
  override val logMessages = arrayListOf<String>()

  override suspend fun intercept(testFunction: CoroutineTestFunction) =
    try {
      LogSinks.add(this)
      testFunction()
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      if (onlyPrintOnFailure) {
        println("---- Captured logcat output ----")
        logMessages.forEach(::println)
        println("---- End captured logcat output ----")
      }
      throw t
    } finally {
      LogSinks.remove(this)
      logMessages.clear()
    }
}

interface ILogcatInterceptor : LogSink {
  val minPriority: LogPriority
  val onlyPrintOnFailure: Boolean
  val logMessages: MutableList<String>

  override fun isLoggable(priority: LogPriority, tag: String) = priority >= minPriority

  override fun log(priority: LogPriority, tag: String, message: String) {
    val logMessage = "$priority $tag $message"
    logMessages += logMessage
    if (!onlyPrintOnFailure) println(logMessage)
  }
}

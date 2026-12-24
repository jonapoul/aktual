package aktual

import aktual.logging.LogSinks
import aktual.test.isEqualToList
import assertk.assertThat
import assertk.assertions.isEmpty
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class LogTest {
  private lateinit var logger: TestLogSink

  @BeforeTest
  fun before() {
    logger = TestLogSink()
    LogSinks.add(logger)
  }

  @AfterTest
  fun after() {
    LogSinks.clear()
  }

  @Test
  fun `Log shortcuts`() {
    log.v { "verbose" }
    logger.assertLatest(priority = VERBOSE, tag = "LogTest", message = "verbose")

    log.d("DebugTag") { "debug" }
    logger.assertLatest(priority = DEBUG, tag = "DebugTag", message = "debug")

    log.i { "info" }
    logger.assertLatest(priority = INFO, tag = "LogTest", message = "info")

    log.w(tag = null) { "warning" }
    logger.assertLatest(priority = WARN, tag = "LogTest", message = "warning")

    log.wtf { "PANIC" }
    logger.assertLatest(priority = ASSERT, tag = "LogTest", message = "PANIC")
  }

  @Test
  fun `Log a message then its stack trace`() {
    log.w(IllegalStateException("oops")) { "message" }
    assertThat(logger.logs.map { it.message.lines().first() })
      .isEqualToList("message", "${IllegalStateException::class.qualifiedName}: oops")
  }

  @Test
  fun `Don't build the message if nothing will log it`() {
    logger.shouldLog = false
    log.i { error("Shouldn't be called") }
    LogSinks.clear()
    log.i { error("Shouldn't be called") }
    assertThat(logger.logs).isEmpty()
  }

  @Test
  fun `Log to every sink that accepts it`() {
    val other = TestLogSink()
    LogSinks.add(other)
    logger.shouldLog = false
    log.i { "hello" }
    assertThat(logger.logs).isEmpty()
    other.assertLatest(priority = INFO, tag = "LogTest", message = "hello")
  }

  @Suppress("LogTagFromReceiver")
  @Test
  fun `Grab tag from the wrapper class inside apply block`() {
    val myString = "abc-123"

    myString.apply { log.i { "my log message" } }

    logger.assertLatest(priority = INFO, tag = "String", message = "my log message")
  }

  @Test
  fun `Grab tag from the receiver inside an extension function`() {
    "abc-123".logFromReceiver()
    logger.assertLatest(priority = INFO, tag = "String", message = "from receiver")

    "abc-123".logFromReceiver(tag = "CustomTag")
    logger.assertLatest(priority = INFO, tag = "CustomTag", message = "from receiver")
  }

  @Test
  fun `Grab tag from the outer class inside a companion object`() {
    logFromCompanion()
    logger.assertLatest(priority = INFO, tag = "LogTest", message = "from companion")

    logFromCompanion(tag = "CustomTag")
    logger.assertLatest(priority = INFO, tag = "CustomTag", message = "from companion")
  }

  private fun String.logFromReceiver(tag: String? = null) = log.i(tag) { "from receiver" }

  private companion object {
    fun logFromCompanion(tag: String? = null) = log.i(tag) { "from companion" }
  }
}

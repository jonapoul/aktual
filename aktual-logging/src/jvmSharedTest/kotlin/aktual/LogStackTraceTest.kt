package aktual

import aktual.logging.LogSinks
import aktual.test.contains
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

// Native stack traces look different
class LogStackTraceTest {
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

  // don't add another test above this - it depends on the line number
  @Test
  fun logException() {
    val e = IllegalStateException("SOMETHING BROKE")
    log.e { e.stackTraceToString() }
    val latest = logger.latestLog
    assertThat(latest?.priority).isEqualTo(ERROR)
    assertThat(latest?.tag).isEqualTo("LogStackTraceTest")
    val msg = latest?.message.orEmpty()
    assertThat(msg)
      .contains("java.lang.IllegalStateException: SOMETHING BROKE")
      .contains("at aktual.LogStackTraceTest.logException(LogStackTraceTest.kt:29)")
  }
}

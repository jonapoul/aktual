package aktual.logging

import aktual.log
import android.util.Log
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class AktualAndroidLogcatLoggerTest {
  @BeforeTest
  fun before() {
    LogSinks.clear()
  }

  @AfterTest
  fun after() {
    LogSinks.clear()
  }

  @Test
  fun `Log to logcat`() {
    // given
    LogSinks.add(AktualAndroidLogcatLogger(VERBOSE))

    // when
    log.i { "Hello world" }

    // then
    val expected =
      ShadowLog.LogItem(Log.INFO, "AktualAndroidLogcatLoggerTest", "ACTUAL: Hello world", null)
    assertThat(ShadowLog.getLogs().last()).isEqualTo(expected)
  }

  @Test
  fun `Split long messages by line, then by length`() {
    // given
    val logger = AktualAndroidLogcatLogger(VERBOSE)

    // when
    logger.log(ERROR, "TAG", "a\n\n" + "b".repeat(5000))

    // then
    val messages = ShadowLog.getLogsForTag("TAG").map { it.msg }
    assertThat(messages).isEqualTo(listOf("ACTUAL: a", "", "b".repeat(4000), "b".repeat(1000)))
  }
}

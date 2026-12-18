package aktual.logging

import aktual.core.model.CrashFile
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class CrashReportFormatTest {
  @Test
  fun `Format and parse round trip`() {
    val text = CrashReportFormat.format(REPORT)

    assertThat(text)
      .isEqualTo(
        """
        |time: 2026-02-07 16:15:22.572
        |version: 1.2.3 (abc)
        |platform: Linux
        |thread: main
        |
        |java.lang.IllegalStateException: Boom
        |    at Foo.bar(Foo.kt:1)
        |"""
          .trimMargin(),
      )
    assertThat(CrashReportFormat.parse(REPORT.file, text, UTC)).isEqualTo(REPORT)
  }

  @Test
  fun `File names`() {
    assertThat(CrashReportFormat.file(INSTANT))
      .isEqualTo(CrashFile("crash-20260207-161522-572.txt"))
    assertThat(CrashReportFormat.isCrashFile("crash-20260207-161522-572.txt")).isTrue()
    assertThat(CrashReportFormat.isCrashFile("log-2026-02-07.log")).isFalse()
    assertThat(CrashReportFormat.isCrashFile("../crash-20260207-161522-572.txt")).isFalse()
  }

  @Test
  fun `Parse falls back to the file name time`() {
    val report = CrashReportFormat.parse(REPORT.file, "garbage", PARIS)

    assertThat(report?.time).isEqualTo(INSTANT.toLocalDateTime(PARIS))
    assertThat(CrashReportFormat.parse(CrashFile("other.txt"), "garbage", UTC)).isNull()
  }

  @Test
  fun `File name is in UTC`() {
    assertThat(CrashReportFormat.parseFileName("crash-20260207-161522-572.txt")).isEqualTo(INSTANT)
  }

  private companion object {
    const val TRACE =
      """
      |java.lang.IllegalStateException: Boom
      |    at Foo.bar(Foo.kt:1)
      """
        .trimMargin()

    val TIME = LocalDateTime(2026, 2, 7, 16, 15, 22, 572_000_000)
    val INSTANT = TIME.toInstant(offset = ZERO)
    val PARIS = TimeZoneContext.System.get("Europe/Paris")
    val REPORT =
      CrashReport(
        file = CrashFile("crash-20260207-161522-572.txt"),
        time = TIME,
        version = "1.2.3 (abc)",
        platform = "Linux",
        thread = "main",
        stackTrace = TRACE,
      )
  }
}

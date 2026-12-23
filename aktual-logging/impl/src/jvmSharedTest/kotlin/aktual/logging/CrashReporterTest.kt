package aktual.logging

import aktual.test.TemporaryFolder
import aktual.test.TestClock
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.hasSize
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import okio.FileSystem

class CrashReporterTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private var now = Instant.fromEpochMilliseconds(1_770_480_922_572L)

  @Test
  fun `Only report the same throwable once`() {
    val dir = temporaryFolder.newFolder("logs")
    val storage = LogStorage { dir }
    val reporter =
      CrashReporter(
        CrashReportWriter(
          storage = storage,
          version = "1.2.3 (abc)",
          platform = "Test OS",
          clock = TestClock { now },
          timeZone = { UTC },
        ),
      )
    val thread = Thread.currentThread()
    val first = IllegalStateException("First")

    reporter.uncaughtException(thread, first)
    now += 1.minutes
    reporter.uncaughtException(thread, first)
    now += 1.minutes
    reporter.uncaughtException(thread, IllegalStateException("Second"))

    assertThat(FileSystem.SYSTEM.list(storage.crashDirectory())).hasSize(2)
  }
}

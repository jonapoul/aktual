package aktual.logging

import aktual.core.model.CrashFile
import aktual.core.utils.TimeZoneProvider
import aktual.test.TemporaryFolder
import aktual.test.TestClock
import app.cash.burst.InterceptTest
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.prop
import assertk.assertions.startsWith
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import okio.FileSystem
import okio.Path

class CrashReportWriterTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private val fileSystem = FileSystem.SYSTEM
  private lateinit var storage: LogStorage
  private var now = NOW

  @BeforeTest
  fun before() {
    val dir = temporaryFolder.newFolder("logs")
    storage = LogStorage { dir }
  }

  @Test
  fun `Write a report for the throwable`() {
    val throwable = IllegalStateException("Boom")
    val path = writer().write("main", throwable)

    assertThat(path.name).isEqualTo("crash-20260207-161522-572.txt")
    val report =
      CrashReportFormat.parse(CrashFile(path.name), fileSystem.read(path) { readUtf8() }, UTC)
    assertThat(report).isNotNull().all {
      prop(CrashReport::version).isEqualTo("1.2.3 (abc)")
      prop(CrashReport::platform).isEqualTo("Test OS")
      prop(CrashReport::thread).isEqualTo("main")
      prop(CrashReport::summary).isEqualTo(throwable.toString())
      prop(CrashReport::exceptionName).isEqualTo("IllegalStateException")
      prop(CrashReport::stackTrace).startsWith("$throwable\n")
    }
  }

  @Test
  fun `Name the file in UTC whatever the time zone`() {
    val path = writer(timeZone = { PARIS }).write("main", IllegalStateException("Boom"))

    assertThat(path.name).isEqualTo("crash-20260207-161522-572.txt")
  }

  @Test
  fun `Prune reports past the max age`() {
    val writer = writer()
    write(writer, NOW - 31.days)
    val recent = write(writer, NOW - 29.days)
    val latest = write(writer, NOW)

    writer.prune()

    assertThat(names()).containsExactlyInAnyOrder(recent.name, latest.name)
  }

  @Test
  fun `Prune the oldest reports past the max count`() {
    val writer = writer()
    val paths = (0..CrashReportWriter.MAX_COUNT).map { i -> write(writer, NOW - i.minutes) }

    writer.prune()

    val kept = paths.take(CrashReportWriter.MAX_COUNT).map { it.name }
    assertThat(names().sorted()).isEqualTo(kept.sorted())
  }

  private fun writer(timeZone: TimeZoneProvider = TimeZoneProvider { UTC }) =
    CrashReportWriter(
      storage = storage,
      version = "1.2.3 (abc)",
      platform = "Test OS",
      clock = TestClock { now },
      timeZone = timeZone,
      fileSystem = fileSystem,
    )

  private fun write(writer: CrashReportWriter, time: Instant): Path {
    now = time
    return writer.write("main", RuntimeException(time.toLocalDateTime(UTC).toString()))
  }

  private fun names(): List<String> = fileSystem.list(storage.crashDirectory()).map { it.name }

  private companion object {
    // Sat Feb 07 2026 16:15:22.572 UTC
    val NOW = Instant.fromEpochMilliseconds(1_770_480_922_572L)
    val PARIS = TimeZoneContext.System.get("Europe/Paris")
  }
}

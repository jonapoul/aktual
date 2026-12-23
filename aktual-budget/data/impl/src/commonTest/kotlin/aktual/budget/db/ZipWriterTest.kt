package aktual.budget.db

import aktual.core.utils.TimeZoneProvider
import aktual.test.CoTemporaryFolder
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.random.Random
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import okio.Buffer
import okio.ByteString.Companion.EMPTY
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import okio.Path.Companion.toPath
import okio.openZip

class ZipWriterTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  @Test
  fun `Entries read back the same`() = runTest {
    val entries =
      mapOf(
        "empty" to EMPTY,
        "naïve.txt" to "hello".encodeUtf8(),
        "random" to Random(seed = 1).nextBytes(100_000).toByteString(),
        "repeated" to "a".repeat(1_000_000).encodeUtf8(),
      )
    val path = temporaryFolder.root / "test.zip"

    temporaryFolder.fileSystem.write(path) {
      with(ZipWriter(sink = this, MODIFIED)) {
        entries.forEach { [name, contents] -> write(name, Buffer().write(contents)) }
        finish()
      }
    }

    val zip = temporaryFolder.fileSystem.openZip(path)
    val root = "/".toPath()
    val actual = zip.list(root).associate { it.name to zip.read(it) { readByteString() } }
    assertThat(actual).isEqualTo(entries)

    // Zips don't store a time zone, so times are read as local ones
    val millis = zip.metadata(root / "empty").lastModifiedAtMillis!!
    val modified =
      Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZoneProvider.Default.get())
    assertThat(modified).isEqualTo(MODIFIED)
  }

  private companion object {
    val MODIFIED =
      LocalDateTime(year = 2026, month = 11, day = 22, hour = 13, minute = 14, second = 16)
  }
}

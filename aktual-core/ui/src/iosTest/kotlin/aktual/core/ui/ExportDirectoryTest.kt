package aktual.core.ui

import aktual.test.TemporaryFolder
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test

class ExportDirectoryTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  @Test
  fun `Writes the file under its own name`() {
    val path = directory().write(textFile("log.txt", "Hello"))
    assertThat(path.name).isEqualTo("log.txt")
    assertThat(temporaryFolder.fileSystem.read(path) { readUtf8() }).isEqualTo("Hello")
  }

  @Test
  fun `Each export replaces the last`() {
    val directory = directory()
    directory.write(textFile("old.txt", "Old"))
    val path = directory.write(textFile("new.txt", "New"))
    assertThat(temporaryFolder.list(path.parent!!)).containsExactly(path)
  }

  private fun directory() =
    ExportDirectory(temporaryFolder.fileSystem, directory = temporaryFolder / "exports")

  private fun textFile(name: String, text: String) =
    ExportFile(name, write = { sink -> sink.writeUtf8(text) })
}

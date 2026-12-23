package aktual.about.vm

import aktual.test.TemporaryFolder
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import kotlin.test.Test

class DeviceStorageTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  @Test
  fun `Existing directory`() {
    assertThat(deviceStorage(temporaryFolder.root)).isGreaterThan(Zero)
  }

  @Test
  fun `Missing directory`() {
    assertThat(deviceStorage(temporaryFolder.root / "missing")).isEqualTo(Zero)
  }
}

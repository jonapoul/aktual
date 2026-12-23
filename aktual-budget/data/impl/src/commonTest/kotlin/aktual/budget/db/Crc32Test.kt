package aktual.budget.db

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import okio.ByteString.Companion.encodeUtf8

class Crc32Test {
  // Check value from https://reveng.sourceforge.io/crc-catalogue/17plus.htm#crc.cat.crc-32-iso-hdlc
  @Test
  fun `Known CRC`() {
    val crc = Crc32().apply { update("123456789".encodeUtf8()) }
    assertThat(crc.value).isEqualTo(0xCBF43926.toInt())
  }
}

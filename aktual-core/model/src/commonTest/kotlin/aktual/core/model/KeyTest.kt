package aktual.core.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import okio.ByteString.Companion.encodeUtf8

class KeyTest {
  @Test
  fun `Contents redacted from toString`() {
    val encoded = "secret".encodeUtf8()
    val key = Key(raw = SecretKeySpec(encoded.toByteArray(), "AES"), encoded = encoded)
    assertThat(key.toString()).isEqualTo("Key(██)")
  }
}

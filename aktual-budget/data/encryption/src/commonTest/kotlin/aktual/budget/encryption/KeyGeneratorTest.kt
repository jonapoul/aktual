package aktual.budget.encryption

import aktual.core.model.Password
import aktual.core.model.base64
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

// Expected keys come from Python's hashlib.pbkdf2_hmac, so they don't depend on our own code. Like
// upstream, the salt is the base64 text rather than the bytes it encodes
class KeyGeneratorTest {
  @Test
  fun `Legacy iterations`() {
    assertThat(generate("password", LEGACY_ITERATIONS))
      .isEqualTo("FPoKYirsAV7JYglIeD97u6z2g2P4egh/K+D2n5SsG58=")
  }

  @Test
  fun `More iterations`() {
    assertThat(generate("password", iterations = 220_000))
      .isEqualTo("aTObOqkrlma6E8NVKpwRvXq3PHOGtura33YCbS32Jss=")
  }

  @Test
  fun `Password with accents and emoji`() {
    assertThat(generate("pässwörd🔑", LEGACY_ITERATIONS))
      .isEqualTo("BwIFFYkCcVnEnfKRySroHvtIwJg8gxPe8YFJ9A2EAbQ=")
  }

  private fun generate(password: String, iterations: Int): String {
    val salt = "YWN0dWFsLXNhbHQtMTIzNA==".base64()
    return generateKeyFromPassword(Password(password), salt, iterations).encoded.base64()
  }
}

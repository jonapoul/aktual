package aktual.core.tls

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test

class CertificateFingerprintTest {
  @Test
  fun `Formats as colon-separated bytes`() {
    val fingerprint = CertificateFingerprint("0A".repeat(31) + "FF")
    assertThat(fingerprint.toString()).isEqualTo("0A:".repeat(31) + "FF")
  }

  @Test
  fun `Rejects the wrong length`() {
    assertFailure { CertificateFingerprint("0A") }.isInstanceOf<IllegalArgumentException>()
  }

  @Test
  fun `Rejects lowercase and non-hex characters`() {
    assertFailure { CertificateFingerprint("0a".repeat(32)) }
      .isInstanceOf<IllegalArgumentException>()
    assertFailure { CertificateFingerprint("0G".repeat(32)) }
      .isInstanceOf<IllegalArgumentException>()
  }
}

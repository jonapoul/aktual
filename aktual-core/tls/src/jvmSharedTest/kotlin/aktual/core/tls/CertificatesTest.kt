package aktual.core.tls

import aktual.core.tls.TestCertificates.CaSigned
import aktual.core.tls.TestCertificates.Expired
import aktual.core.tls.TestCertificates.SelfSigned
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Instant

class CertificatesTest {
  @Test
  fun `Fingerprint matches openssl`() {
    assertThat(SelfSigned.sha256Fingerprint().toString())
      .isEqualTo(
        "F6:86:A0:E2:7E:8D:D0:07:37:2D:98:3E:11:F9:83:DD:" +
          "FC:F9:45:18:A1:78:CD:EF:B9:91:5B:82:17:90:BE:32",
      )
  }

  @Test
  fun `Self-signed certificate info`() {
    assertThat(SelfSigned.toCertificateInfo())
      .isEqualTo(
        CertificateInfo(
          fingerprint = SelfSigned.sha256Fingerprint(),
          subject = "budget.home.lan",
          issuer = "budget.home.lan",
          isSelfSigned = true,
          expiresAt = Instant.parse("2126-11-11T21:36:34Z"),
        ),
      )
  }

  @Test
  fun `CA-signed certificate info`() {
    assertThat(CaSigned.toCertificateInfo())
      .isEqualTo(
        CertificateInfo(
          fingerprint = CaSigned.sha256Fingerprint(),
          subject = "budget.example.com",
          issuer = "Aktual Test CA",
          isSelfSigned = false,
          expiresAt = Instant.parse("2126-11-11T21:36:34Z"),
        ),
      )
  }

  @Test
  fun `Expired certificate info`() {
    assertThat(Expired.toCertificateInfo().expiresAt)
      .isEqualTo(Instant.parse("2021-01-01T00:00:00Z"))
  }
}

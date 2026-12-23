package aktual.core.tls

import aktual.core.tls.TestCertificates.CaSigned
import aktual.core.tls.TestCertificates.Expired
import aktual.core.tls.TestCertificates.SelfSigned
import app.cash.burst.Burst
import app.cash.burst.burstValues
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import java.security.cert.X509Certificate
import kotlin.test.Test
import okio.ByteString
import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString

// Checks the parser iOS uses against the JVM's own
@Burst
class DerCertificateTest {
  @Test
  fun `Matches the JVM`(
    certificate: X509Certificate = burstValues(SelfSigned, CaSigned, Expired),
  ) {
    assertThat(parseCertificate(certificate.encoded.toByteString()))
      .isEqualTo(certificate.toCertificateInfo())
  }

  @Test
  fun `Rejects bytes that aren't a certificate`(
    bytes: ByteString =
      burstValues(
        EMPTY,
        "not a certificate".encodeUtf8(),
        "3000".decodeHex(),
        "30023000".decodeHex(),
        SelfSigned.encoded.toByteString().substring(0, 100),
      ),
  ) {
    assertFailure { parseCertificate(bytes) }.isInstanceOf<IllegalArgumentException>()
  }
}

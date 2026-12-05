package aktual.core.tls

import aktual.core.tls.TestCertificates.OtherSelfSigned
import aktual.core.tls.TestCertificates.SelfSigned
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.mockk.every
import io.mockk.mockk
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLSession
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class TrustingHostnameVerifierTest {
  private lateinit var trusted: FakeTrustedCertificates
  private var fallbackResult = false
  private lateinit var verifier: TrustingHostnameVerifier

  @BeforeTest
  fun before() {
    trusted = FakeTrustedCertificates()
    fallbackResult = false
    verifier = TrustingHostnameVerifier(trusted, HostnameVerifier { _, _ -> fallbackResult })
  }

  @Test
  fun `Accepts what the fallback accepts`() {
    fallbackResult = true
    assertThat(verifier.verify(HOST, session(SelfSigned, PORT))).isTrue()
  }

  @Test
  fun `Accepts a trusted certificate the fallback refuses`() = runTest {
    trusted.trust(HostAndPort(HOST, PORT), SelfSigned.toCertificateInfo())
    assertThat(verifier.verify(HOST, session(SelfSigned, PORT))).isTrue()
  }

  @Test
  fun `Refuses an untrusted certificate`() {
    assertThat(verifier.verify(HOST, session(SelfSigned, PORT))).isFalse()
  }

  @Test
  fun `Refuses a different certificate or port`() = runTest {
    trusted.trust(HostAndPort(HOST, PORT), SelfSigned.toCertificateInfo())
    assertThat(verifier.verify(HOST, session(OtherSelfSigned, PORT))).isFalse()
    assertThat(verifier.verify(HOST, session(SelfSigned, port = 443))).isFalse()
  }

  private fun session(cert: X509Certificate, port: Int): SSLSession = mockk {
    every { peerCertificates } returns arrayOf(cert)
    every { peerPort } returns port
  }

  private companion object {
    const val HOST = "192.168.1.20"
    const val PORT = 5006
  }
}

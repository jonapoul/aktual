package aktual.core.tls

import aktual.core.tls.TestCertificates.CaSigned
import aktual.core.tls.TestCertificates.Expired
import aktual.core.tls.TestCertificates.OtherSelfSigned
import aktual.core.tls.TestCertificates.SelfSigned
import aktual.core.tls.TestCertificates.engine
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class TrustingTrustManagerTest {
  private lateinit var trusted: FakeTrustedCertificates
  private lateinit var rejected: FakeRejectedCertificates
  private lateinit var trustManager: TrustingTrustManager

  @BeforeTest
  fun before() {
    trusted = FakeTrustedCertificates()
    rejected = FakeRejectedCertificates()
    trustManager = TrustingTrustManager(TestCertificates.platformTrustManager(), trusted, rejected)
  }

  @Test
  fun `Platform trust passes`() {
    check(CaSigned, HostAndPort("budget.example.com", 443))
    assertThat(rejected.recorded).isEmpty()
  }

  @Test
  fun `Untrusted certificate fails and is recorded`() {
    assertFailure { check(SelfSigned, HOME) }.isInstanceOf<CertificateException>()
    assertThat(rejected.recorded).isEqualTo(mapOf(HOME to SelfSigned.toCertificateInfo()))
  }

  @Test
  fun `Trusted fingerprint passes`() = runTest {
    trusted.trust(HOME, SelfSigned.toCertificateInfo())
    check(SelfSigned, HOME)
    assertThat(rejected.recorded).isEmpty()
  }

  @Test
  fun `Different fingerprint on the same host fails and is recorded`() = runTest {
    trusted.trust(HOME, SelfSigned.toCertificateInfo())
    assertFailure { check(OtherSelfSigned, HOME) }.isInstanceOf<CertificateException>()
    assertThat(rejected.recorded).isEqualTo(mapOf(HOME to OtherSelfSigned.toCertificateInfo()))
  }

  @Test
  fun `Trusted fingerprint on another port fails`() = runTest {
    trusted.trust(HOME, SelfSigned.toCertificateInfo())
    val otherPort = HOME.copy(port = 443)
    assertFailure { check(SelfSigned, otherPort) }.isInstanceOf<CertificateException>()
    assertThat(rejected.recorded).isEqualTo(mapOf(otherPort to SelfSigned.toCertificateInfo()))
  }

  @Test
  fun `Trusted fingerprint passes after the certificate expires`() = runTest {
    val oldHost = HostAndPort("old.home.lan", 5006)
    trusted.trust(oldHost, Expired.toCertificateInfo())
    check(Expired, oldHost)
    assertThat(rejected.recorded).isEmpty()
  }

  @Test
  fun `Without a host, only the platform decides`() = runTest {
    trusted.trust(HOME, SelfSigned.toCertificateInfo())
    assertFailure { trustManager.checkServerTrusted(arrayOf(SelfSigned), AUTH_TYPE) }
      .isInstanceOf<CertificateException>()
    assertThat(rejected.recorded).isEmpty()
  }

  private fun check(cert: X509Certificate, hostAndPort: HostAndPort) =
    trustManager.checkServerTrusted(arrayOf(cert), AUTH_TYPE, engine(hostAndPort))

  private companion object {
    val HOME = HostAndPort("budget.home.lan", 5006)
    const val AUTH_TYPE = "ECDHE_ECDSA"
  }
}

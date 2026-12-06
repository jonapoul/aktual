package aktual.prefs.vm.certificates

import aktual.core.tls.CertificateFingerprint
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import aktual.core.tls.TrustedCertificates
import aktual.test.unconfinedViewModelContext
import alakazam.test.TestClock
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class TrustedCertificatesSettingsViewModelTest {
  private val trusted = FakeTrustedCertificates()

  @Test
  fun `List trusted certificates sorted by host with their expiry`() = runTest {
    trusted.trust(HostAndPort("nas.local", 8443), info(expiresAt = NOW - 1.days))
    trusted.trust(HostAndPort("budget.lan", 5006), info(expiresAt = NOW + 400.days))
    trusted.trust(HostAndPort("budget.lan", 443), info(expiresAt = NOW + 10.days))

    viewModel().state.test {
      assertThat(awaitItem().certificates.map { it.certificate.hostAndPort to it.expiry })
        .containsExactly(
          HostAndPort("budget.lan", 443) to CertificateExpiry.ExpiresSoon,
          HostAndPort("budget.lan", 5006) to CertificateExpiry.Valid,
          HostAndPort("nas.local", 8443) to CertificateExpiry.Expired,
        )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Remove a trusted certificate`() = runTest {
    val host = HostAndPort("budget.lan", 5006)
    trusted.trust(host, info(expiresAt = NOW + 400.days))
    val viewModel = viewModel()

    viewModel.state.test {
      assertThat(awaitItem().certificates.map { it.certificate.hostAndPort }).containsExactly(host)

      viewModel.remove(host)
      assertThat(awaitItem().certificates).isEmpty()
    }
  }

  private fun TestScope.viewModel() =
    TrustedCertificatesSettingsViewModel(
      trustedCertificates = trusted,
      clock = TestClock(NOW),
      viewModelContext = unconfinedViewModelContext,
    )

  private fun info(expiresAt: Instant) =
    CertificateInfo(
      fingerprint =
        CertificateFingerprint("B74E0D91C26AF3185DE0279B44A1CC038F7216BDE9503AD4610CA8F72B95E47D"),
      subject = "budget.lan",
      issuer = "budget.lan",
      isSelfSigned = true,
      expiresAt = expiresAt,
    )

  private class FakeTrustedCertificates : TrustedCertificates {
    private val certificates = MutableStateFlow(emptyList<TrustedCertificate>())
    override val all: StateFlow<List<TrustedCertificate>> = certificates

    override fun get(hostAndPort: HostAndPort): TrustedCertificate? =
      all.value.firstOrNull { it.hostAndPort == hostAndPort }

    override suspend fun trust(hostAndPort: HostAndPort, info: CertificateInfo) {
      certificates.update { list ->
        list.filter { it.hostAndPort != hostAndPort } + TrustedCertificate(hostAndPort, info, NOW)
      }
    }

    override suspend fun remove(hostAndPort: HostAndPort) {
      certificates.update { list -> list.filter { it.hostAndPort != hostAndPort } }
    }
  }

  private companion object {
    val NOW = Instant.parse("2026-12-06T00:00:00Z")
  }
}

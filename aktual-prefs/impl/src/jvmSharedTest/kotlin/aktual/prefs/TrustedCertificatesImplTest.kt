package aktual.prefs

import aktual.core.tls.CertificateFingerprint
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import aktual.di.AppCoroutineScope
import aktual.test.TestClock
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class TrustedCertificatesImplTest {
  private var now = Instant.fromEpochSeconds(1_000)

  private fun runCertsTest(
    testBody: suspend TestScope.(TrustedCertificatesImpl, AppPreferences) -> Unit,
  ): TestResult = runTest {
    val preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val scope =
      AppCoroutineScope(CoroutineScope(backgroundScope.coroutineContext + unconfinedDispatcher))
    testBody(TrustedCertificatesImpl(preferences, scope, TestClock { now }), preferences)
  }

  @Test
  fun `Trusts and removes certificates`() = runCertsTest { certificates, _ ->
    certificates.all.test {
      assertThatNextEmissionIsEqualTo(emptyList())

      certificates.trust(HOME, INFO_1)
      val trusted = TrustedCertificate(HOME, INFO_1, trustedAt = now)
      assertThatNextEmissionIsEqualTo(listOf(trusted))
      assertThat(certificates[HOME]).isEqualTo(trusted)
      assertThat(certificates[HOME_HTTPS]).isNull()

      certificates.remove(HOME)
      assertThatNextEmissionIsEqualTo(emptyList())
      assertThat(certificates[HOME]).isNull()
    }
  }

  @Test
  fun `Trusting again for the same host and port replaces the old one`() =
    runCertsTest { certificates, _ ->
      certificates.all.test {
        assertThatNextEmissionIsEqualTo(emptyList())
        certificates.trust(HOME, INFO_1)
        awaitItem()

        now = Instant.fromEpochSeconds(2_000)
        certificates.trust(HOME, INFO_2)
        assertThatNextEmissionIsEqualTo(listOf(TrustedCertificate(HOME, INFO_2, trustedAt = now)))
      }
    }

  @Test
  fun `Stored certificates survive a round trip`() = runCertsTest { certificates, preferences ->
    certificates.trust(HOME, INFO_1)
    certificates.trust(OTHER, INFO_2)
    assertThat(preferences.trustedCertificates.get())
      .isEqualTo(
        listOf(
          TrustedCertificate(HOME, INFO_1, trustedAt = now),
          TrustedCertificate(OTHER, INFO_2, trustedAt = now),
        ),
      )
  }

  @Test
  fun `Unreadable stored value falls back to empty`() = runTest {
    val dataStore = buildPreferences(unconfinedDispatcher)
    dataStore.edit { it[stringPreferencesKey("trustedCertificates")] = "not json" }
    assertThat(AppPreferencesImpl(dataStore).trustedCertificates.get()).isEqualTo(emptyList())
  }

  private companion object {
    val HOME = HostAndPort("budget.home.lan", 5006)
    val HOME_HTTPS = HostAndPort("budget.home.lan", 443)
    val OTHER = HostAndPort("192.168.1.20", 5006)

    val INFO_1 =
      CertificateInfo(
        fingerprint = CertificateFingerprint("AB".repeat(32)),
        subject = "budget.home.lan",
        issuer = "budget.home.lan",
        isSelfSigned = true,
        expiresAt = Instant.parse("2027-03-14T00:00:00Z"),
      )

    val INFO_2 =
      INFO_1.copy(fingerprint = CertificateFingerprint("CD".repeat(32)), isSelfSigned = false)
  }
}

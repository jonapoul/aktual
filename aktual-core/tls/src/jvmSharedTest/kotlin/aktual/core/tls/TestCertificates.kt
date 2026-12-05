package aktual.core.tls

import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

// Generated with openssl, valid until 2126. SELF_SIGNED and OTHER_SELF_SIGNED are both for
// budget.home.lan. CA_SIGNED is for budget.example.com, signed by TEST_CA. EXPIRED is a
// self-signed certificate for old.home.lan that expired on 1 January 2021
internal object TestCertificates {
  val SelfSigned = parse(SELF_SIGNED)
  val OtherSelfSigned = parse(OTHER_SELF_SIGNED)
  val TestCa = parse(TEST_CA)
  val CaSigned = parse(CA_SIGNED)
  val Expired = parse(EXPIRED)

  // Trusts only TEST_CA, like the platform would trust a public CA. Not an
  // X509ExtendedTrustManager, so it needs no handshake session
  @Suppress("CustomX509TrustManager")
  fun platformTrustManager(): X509TrustManager {
    val keyStore = KeyStore.getInstance(KeyStore.getDefaultType())
    keyStore.load(null, null)
    keyStore.setCertificateEntry("ca", TestCa)
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    factory.init(keyStore)
    val delegate = factory.trustManagers.filterIsInstance<X509TrustManager>().single()
    return object : X509TrustManager by delegate {}
  }

  fun engine(hostAndPort: HostAndPort): SSLEngine {
    val context = SSLContext.getInstance("TLS")
    context.init(null, null, null)
    return context.createSSLEngine(hostAndPort.host, hostAndPort.port)
  }

  private fun parse(pem: String): X509Certificate =
    CertificateFactory.getInstance("X.509").generateCertificate(pem.byteInputStream())
      as X509Certificate
}

internal class FakeTrustedCertificates : TrustedCertificates {
  private val certificates = MutableStateFlow(emptyList<TrustedCertificate>())
  override val all: StateFlow<List<TrustedCertificate>> = certificates

  override fun get(hostAndPort: HostAndPort): TrustedCertificate? =
    all.value.firstOrNull { it.hostAndPort == hostAndPort }

  override suspend fun trust(hostAndPort: HostAndPort, info: CertificateInfo) {
    certificates.update { list ->
      list.filter { it.hostAndPort != hostAndPort } +
        TrustedCertificate(hostAndPort, info, Instant.fromEpochSeconds(0))
    }
  }

  override suspend fun remove(hostAndPort: HostAndPort) {
    certificates.update { list -> list.filter { it.hostAndPort != hostAndPort } }
  }
}

internal class FakeRejectedCertificates : RejectedCertificates {
  val recorded = mutableMapOf<HostAndPort, CertificateInfo>()

  override fun get(hostAndPort: HostAndPort): CertificateInfo? = recorded[hostAndPort]

  override fun record(hostAndPort: HostAndPort, info: CertificateInfo) {
    recorded[hostAndPort] = info
  }

  override fun clear(hostAndPort: HostAndPort) {
    recorded.remove(hostAndPort)
  }
}

private val SELF_SIGNED =
  """
  -----BEGIN CERTIFICATE-----
  MIIBpzCCAU2gAwIBAgIUH3iDwJrcyKw82TTebz8OcZGeC7IwCgYIKoZIzj0EAwIw
  GjEYMBYGA1UEAwwPYnVkZ2V0LmhvbWUubGFuMCAXDTI2MTIwNTIxMzYzNFoYDzIx
  MjYxMTExMjEzNjM0WjAaMRgwFgYDVQQDDA9idWRnZXQuaG9tZS5sYW4wWTATBgcq
  hkjOPQIBBggqhkjOPQMBBwNCAASShzWBUxYNcltpFZXIkNh6xvTONHf8Qte7QwXo
  bP2eOKtmY6SV8CqQsA6DZX2w9Fk2WgphodPlAKeiNhJGzG9so28wbTAdBgNVHQ4E
  FgQUId6wARW6xVHGHRmAR7GT/fJoMCYwHwYDVR0jBBgwFoAUId6wARW6xVHGHRmA
  R7GT/fJoMCYwDwYDVR0TAQH/BAUwAwEB/zAaBgNVHREEEzARgg9idWRnZXQuaG9t
  ZS5sYW4wCgYIKoZIzj0EAwIDSAAwRQIhAMnz0wF64NdP9x6f+MVB6CTVngu9qQua
  ye6AilUE0byaAiBPs4YKcGkw9O9Ads/9btRQBnIY1b0ajgRLpcxxcjSSPg==
  -----END CERTIFICATE-----
  """
    .trimIndent()

private val OTHER_SELF_SIGNED =
  """
  -----BEGIN CERTIFICATE-----
  MIIBpzCCAU2gAwIBAgIUeqE7gowtde14xLClmhcF6ugsdbwwCgYIKoZIzj0EAwIw
  GjEYMBYGA1UEAwwPYnVkZ2V0LmhvbWUubGFuMCAXDTI2MTIwNTIxMzYzOFoYDzIx
  MjYxMTExMjEzNjM4WjAaMRgwFgYDVQQDDA9idWRnZXQuaG9tZS5sYW4wWTATBgcq
  hkjOPQIBBggqhkjOPQMBBwNCAAT3GQgHA8Po77xKh5RfLTACeT7JtEFti9r5GOn0
  oC52YFLsTQfbvb6GNUZZeeQuACAx/WRPwxS/2wV9Q8XrLZJFo28wbTAdBgNVHQ4E
  FgQUXkAgtUifHO20wRH+XWiSUIkXY0MwHwYDVR0jBBgwFoAUXkAgtUifHO20wRH+
  XWiSUIkXY0MwDwYDVR0TAQH/BAUwAwEB/zAaBgNVHREEEzARgg9idWRnZXQuaG9t
  ZS5sYW4wCgYIKoZIzj0EAwIDSAAwRQIgZ+HuGhzpomXM/zypXwvsARCFP8V3AefV
  saOXOJLUtpMCIQCE75MO2Ff9eDoTCTsIuAS7RuMKP2ky0n5fzNzRDqC3qQ==
  -----END CERTIFICATE-----
  """
    .trimIndent()

private val TEST_CA =
  """
  -----BEGIN CERTIFICATE-----
  MIIBmTCCAT+gAwIBAgIUDO3svbc8pGbe1HIGMnhLs8/IIMUwCgYIKoZIzj0EAwIw
  GTEXMBUGA1UEAwwOQWt0dWFsIFRlc3QgQ0EwIBcNMjYxMjA1MjEzNjM0WhgPMjEy
  NjExMTEyMTM2MzRaMBkxFzAVBgNVBAMMDkFrdHVhbCBUZXN0IENBMFkwEwYHKoZI
  zj0CAQYIKoZIzj0DAQcDQgAElIatbDneZMAb66KIKCGRAQMIx+8zPMISfuGxmwG/
  IjS0yTNm1r2YHpBA4SaO+SW+mf4jKTz8M/ZAssZECAUM2aNjMGEwHQYDVR0OBBYE
  FGUroomQ8fo1uzQ+6WLwCZ7L4KsvMB8GA1UdIwQYMBaAFGUroomQ8fo1uzQ+6WLw
  CZ7L4KsvMA8GA1UdEwEB/wQFMAMBAf8wDgYDVR0PAQH/BAQDAgIEMAoGCCqGSM49
  BAMCA0gAMEUCICvzJE/GjEu4WrKFwsRISJVDSVewt6p30LdAJft7UcAuAiEA9i8t
  j8kWlQPNPH+CaePD1hFbp+1QW5A2e3XjXR6tYU0=
  -----END CERTIFICATE-----
  """
    .trimIndent()

private val CA_SIGNED =
  """
  -----BEGIN CERTIFICATE-----
  MIIBsDCCAVagAwIBAgIUCWhsFFQS/iy8KlljRMIqAkBTRaMwCgYIKoZIzj0EAwIw
  GTEXMBUGA1UEAwwOQWt0dWFsIFRlc3QgQ0EwIBcNMjYxMjA1MjEzNjM0WhgPMjEy
  NjExMTEyMTM2MzRaMB0xGzAZBgNVBAMMEmJ1ZGdldC5leGFtcGxlLmNvbTBZMBMG
  ByqGSM49AgEGCCqGSM49AwEHA0IABP1Gn1jHAo7jpoGXfQ4sjD5su2h0y5Vr5Utv
  yvF5o6hbfODIEtyQs7Mev0NAMMPhxIAEPROyUVPYHd1XnswTw7GjdjB0MB0GA1Ud
  EQQWMBSCEmJ1ZGdldC5leGFtcGxlLmNvbTATBgNVHSUEDDAKBggrBgEFBQcDATAd
  BgNVHQ4EFgQURMSkdoXKDJW5ZMTfSpHY+32vm9EwHwYDVR0jBBgwFoAUZSuiiZDx
  +jW7ND7pYvAJnsvgqy8wCgYIKoZIzj0EAwIDSAAwRQIhAMF+yiDhfX6qlfDNNBEX
  I0pl94MseTEA2BOUdUfrK28vAiBzN9yqkxVaZ3+m+Sxhg5HhO/qf7ySkxMh7ou7p
  YIbhhg==
  -----END CERTIFICATE-----
  """
    .trimIndent()

private val EXPIRED =
  """
  -----BEGIN CERTIFICATE-----
  MIIBVzCB/aADAgECAgEBMAoGCCqGSM49BAMCMBcxFTATBgNVBAMMDG9sZC5ob21l
  LmxhbjAeFw0yMDAxMDEwMDAwMDBaFw0yMTAxMDEwMDAwMDBaMBcxFTATBgNVBAMM
  DG9sZC5ob21lLmxhbjBZMBMGByqGSM49AgEGCCqGSM49AwEHA0IABNHbYpH9a+JF
  kI2Ezixn7mbPQXoRwvazNDpKgfOYf2fu7WA5YuWas/Laxny+uKLizOAIFK+deB6B
  DjUFCuf67y6jOjA4MBcGA1UdEQQQMA6CDG9sZC5ob21lLmxhbjAdBgNVHQ4EFgQU
  YVdAsYf87RAglIR15rqJ6XY4ewUwCgYIKoZIzj0EAwIDSQAwRgIhANlT3PcPpnkl
  U4aSE5luayE0QbCKsK2Et46uxzKG+i8FAiEArJKCR7EQ3KrmDmqSAV8xIaZiOyea
  v86EKFRi342iJH4=
  -----END CERTIFICATE-----
  """
    .trimIndent()

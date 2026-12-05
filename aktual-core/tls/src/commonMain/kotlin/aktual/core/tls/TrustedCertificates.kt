package aktual.core.tls

import kotlinx.coroutines.flow.StateFlow

/** Certificates the user chose to trust, each for one host and port only. */
interface TrustedCertificates {
  val all: StateFlow<List<TrustedCertificate>>

  /** Called during a TLS handshake, so it can't suspend. */
  operator fun get(hostAndPort: HostAndPort): TrustedCertificate?

  suspend fun trust(hostAndPort: HostAndPort, info: CertificateInfo)

  suspend fun remove(hostAndPort: HostAndPort)
}

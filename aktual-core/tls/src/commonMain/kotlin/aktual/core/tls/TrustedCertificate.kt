package aktual.core.tls

import kotlin.time.Instant

data class TrustedCertificate(
  val hostAndPort: HostAndPort,
  val info: CertificateInfo,
  val trustedAt: Instant,
)

package aktual.core.tls

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

@Immutable
data class TrustedCertificate(
  val hostAndPort: HostAndPort,
  val info: CertificateInfo,
  val trustedAt: Instant,
)

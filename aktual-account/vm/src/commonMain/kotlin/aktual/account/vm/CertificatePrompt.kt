package aktual.account.vm

import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import androidx.compose.runtime.Immutable

/** [previous] is the certificate trusted before for this host and port, if it has changed. */
@Immutable
value class CertificatePrompt(
  val hostAndPort: HostAndPort,
  val certificate: CertificateInfo,
  val previous: TrustedCertificate?,
  val isTrusting: Boolean,
  val isExpired: Boolean,
)

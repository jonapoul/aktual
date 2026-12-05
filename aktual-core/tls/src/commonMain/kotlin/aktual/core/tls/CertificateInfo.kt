package aktual.core.tls

import kotlin.time.Instant

data class CertificateInfo(
  val fingerprint: CertificateFingerprint,
  val subject: String,
  val issuer: String,
  val isSelfSigned: Boolean,
  val expiresAt: Instant,
)

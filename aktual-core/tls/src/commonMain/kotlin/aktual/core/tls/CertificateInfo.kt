package aktual.core.tls

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

@Immutable
data class CertificateInfo(
  val fingerprint: CertificateFingerprint,
  val subject: String,
  val issuer: String,
  val isSelfSigned: Boolean,
  val expiresAt: Instant,
)

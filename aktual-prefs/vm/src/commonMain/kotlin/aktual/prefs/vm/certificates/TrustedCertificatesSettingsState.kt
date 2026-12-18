package aktual.prefs.vm.certificates

import aktual.core.tls.TrustedCertificate
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
value class TrustedCertificatesSettingsState(
  val certificates: ImmutableList<TrustedCertificateItem>,
)

@Immutable
value class TrustedCertificateItem(
  val certificate: TrustedCertificate,
  val expiry: CertificateExpiry,
)

enum class CertificateExpiry {
  Valid,
  ExpiresSoon,
  Expired,
}

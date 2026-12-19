package aktual.account.vm

import aktual.core.model.ServerUrl
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate

internal sealed interface ConfirmResult {
  value class Failed(val reason: String) : ConfirmResult

  value class Succeeded(val isBootstrapped: Boolean) : ConfirmResult

  // Failed to connect to a local network address without the permission
  value object LocalNetworkBlocked : ConfirmResult

  // The server's certificate was refused, and the user can choose to trust it
  value class UntrustedCertificate(
    val url: ServerUrl,
    val hostAndPort: HostAndPort,
    val certificate: CertificateInfo,
    val previous: TrustedCertificate?,
  ) : ConfirmResult
}

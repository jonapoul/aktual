package aktual.account.vm

import aktual.core.tls.HostAndPort

sealed interface ServerUrlError {
  value class Failed(val message: String) : ServerUrlError

  // Failed to connect to a local network address without the permission
  value object LocalNetworkBlocked : ServerUrlError

  // The user closed the certificate sheet without trusting it
  @JvmInline value class UntrustedCertificate(val hostAndPort: HostAndPort) : ServerUrlError
}

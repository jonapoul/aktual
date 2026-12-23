package aktual.account.vm

import aktual.core.tls.HostAndPort
import kotlin.jvm.JvmInline

sealed interface ServerUrlError {
  data class Failed(val message: String) : ServerUrlError

  // Failed to connect to a local network address without the permission
  data object LocalNetworkBlocked : ServerUrlError

  // The user closed the certificate sheet without trusting it
  @JvmInline value class UntrustedCertificate(val hostAndPort: HostAndPort) : ServerUrlError
}

package aktual.core.tls

import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class RejectedCertificatesImpl internal constructor() : RejectedCertificates {
  // Written from whichever thread the handshake runs on
  private val certificates = MutableStateFlow(emptyMap<HostAndPort, CertificateInfo>())

  override fun get(hostAndPort: HostAndPort): CertificateInfo? = certificates.value[hostAndPort]

  override fun record(hostAndPort: HostAndPort, info: CertificateInfo) = certificates.update {
    it + (hostAndPort to info)
  }

  override fun clear(hostAndPort: HostAndPort) = certificates.update { it - hostAndPort }
}

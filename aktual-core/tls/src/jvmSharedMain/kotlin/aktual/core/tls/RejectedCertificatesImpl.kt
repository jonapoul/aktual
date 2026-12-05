package aktual.core.tls

import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import java.util.concurrent.ConcurrentHashMap

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class RejectedCertificatesImpl internal constructor() : RejectedCertificates {
  private val certificates = ConcurrentHashMap<HostAndPort, CertificateInfo>()

  override fun get(hostAndPort: HostAndPort): CertificateInfo? = certificates[hostAndPort]

  override fun record(hostAndPort: HostAndPort, info: CertificateInfo) {
    certificates[hostAndPort] = info
  }

  override fun clear(hostAndPort: HostAndPort) {
    certificates.remove(hostAndPort)
  }
}

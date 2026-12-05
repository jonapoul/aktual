package aktual.prefs

import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import aktual.core.tls.TrustedCertificates
import aktual.core.utils.mapState
import aktual.di.AppCoroutineScope
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class TrustedCertificatesImpl
internal constructor(
  preferences: AppPreferences,
  scope: AppCoroutineScope,
  private val clock: Clock,
) : TrustedCertificates {
  private val preference = preferences.trustedCertificates
  private val mutex = Mutex()

  // Null until the first load
  private val loaded: StateFlow<List<TrustedCertificate>?> =
    preference.asFlow().stateIn(scope, Eagerly, initialValue = null)

  override val all: StateFlow<List<TrustedCertificate>> = loaded.mapState { it.orEmpty() }

  override fun get(hostAndPort: HostAndPort): TrustedCertificate? {
    // A handshake can run before the first load finishes
    val certificates = loaded.value ?: runBlocking { preference.get() }
    return certificates.firstOrNull { it.hostAndPort == hostAndPort }
  }

  override suspend fun trust(hostAndPort: HostAndPort, info: CertificateInfo) {
    val certificate = TrustedCertificate(hostAndPort, info, trustedAt = clock.now())
    update { list -> list.filter { it.hostAndPort != hostAndPort } + certificate }
  }

  override suspend fun remove(hostAndPort: HostAndPort) {
    update { list -> list.filter { it.hostAndPort != hostAndPort } }
  }

  private suspend fun update(transform: (List<TrustedCertificate>) -> List<TrustedCertificate>) {
    mutex.withLock { preference.set(transform(preference.get())) }
  }
}

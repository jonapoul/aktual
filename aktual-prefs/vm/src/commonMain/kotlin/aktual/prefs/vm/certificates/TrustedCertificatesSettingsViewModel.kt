package aktual.prefs.vm.certificates

import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import aktual.core.tls.TrustedCertificates
import aktual.core.utils.mapState
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class TrustedCertificatesSettingsViewModel
internal constructor(
  private val trustedCertificates: TrustedCertificates,
  private val clock: Clock,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  val state: StateFlow<TrustedCertificatesSettingsState> =
    trustedCertificates.all.mapState { all ->
      TrustedCertificatesSettingsState(
        certificates =
          all
            .sortedBy { it.hostAndPort.toString() }
            .map { TrustedCertificateItem(it, it.expiry()) }
            .toImmutableList(),
      )
    }

  fun remove(hostAndPort: HostAndPort) {
    viewModelScope.launch { trustedCertificates.remove(hostAndPort) }
  }

  private fun TrustedCertificate.expiry(): CertificateExpiry {
    val now = clock.now()
    return when {
      info.expiresAt < now -> Expired
      info.expiresAt < now + EXPIRES_SOON -> ExpiresSoon
      else -> Valid
    }
  }

  private companion object {
    val EXPIRES_SOON = 30.days
  }
}

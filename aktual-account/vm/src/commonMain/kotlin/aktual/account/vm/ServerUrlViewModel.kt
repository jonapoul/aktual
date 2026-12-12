package aktual.account.vm

import aktual.budget.demo.DemoBudget
import aktual.core.model.AktualVersions
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.BuildConfig
import aktual.core.model.Protocol
import aktual.core.model.ServerUrl
import aktual.core.utils.ResettableStateFlow
import aktual.core.utils.finally
import aktual.core.utils.mapState
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ServerUrlViewModel
internal constructor(
  private val demoBudget: DemoBudget,
  private val connector: ServerConnector,
  clock: Clock,
  versionsStateHolder: AktualVersionsStateHolder,
  buildConfig: BuildConfig,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableIsLoading = ResettableStateFlow(value = false)
  private val mutableBaseUrl = MutableStateFlow(buildConfig.defaultServerUrl?.baseUrl.orEmpty())
  private val mutableProtocol = MutableStateFlow(buildConfig.defaultServerUrl?.protocol ?: Https)
  private val mutableConfirmResult = ResettableStateFlow<ConfirmResult?>(value = null)
  private val mutableNavDestination = Channel<NavDestination>()
  private val mutablePermissionRequests = Channel<Unit>(capacity = Channel.CONFLATED)
  private val isCertificateSheetOpen = ResettableStateFlow(value = false)
  private val isTrustingCertificate = ResettableStateFlow(value = false)

  // The URL confirmed while waiting for a permission result. Null in a new VM after process death
  private val pendingUrl = MutableStateFlow<ServerUrl?>(value = null)
  private var permissionCheckJob: Job? = null

  val versions: StateFlow<AktualVersions> = versionsStateHolder.asStateFlow()

  val baseUrl: StateFlow<String> = mutableBaseUrl.asStateFlow()
  val protocol: StateFlow<Protocol> = mutableProtocol.asStateFlow()
  val isLoading: StateFlow<Boolean> = mutableIsLoading.asStateFlow()

  val isEnabled: StateFlow<Boolean> = baseUrl.mapState { it.isNotBlank() }

  val navDestination: ReceiveChannel<NavDestination> = mutableNavDestination

  // Asks the UI to request local network permission, then call onLocalNetworkPermissionResult
  val localNetworkPermissionRequests: ReceiveChannel<Unit> = mutablePermissionRequests

  val error: StateFlow<ServerUrlError?> =
    viewModelScope.launchMolecule(Immediate) {
      val confirmResult by mutableConfirmResult.collectAsState()
      val isSheetOpen by isCertificateSheetOpen.collectAsState()
      when (val result = confirmResult) {
        is Failed -> ServerUrlError.Failed(message = "Failed: ${result.reason}")
        LocalNetworkBlocked -> ServerUrlError.LocalNetworkBlocked
        is UntrustedCertificate ->
          if (isSheetOpen) null else ServerUrlError.UntrustedCertificate(result.hostAndPort)
        is Succeeded,
        null -> null
      }
    }

  val certificatePrompt: StateFlow<CertificatePrompt?> =
    viewModelScope.launchMolecule(Immediate) {
      val confirmResult by mutableConfirmResult.collectAsState()
      val isSheetOpen by isCertificateSheetOpen.collectAsState()
      val isTrusting by isTrustingCertificate.collectAsState()
      val result = confirmResult
      if (result is UntrustedCertificate && isSheetOpen) {
        CertificatePrompt(
          hostAndPort = result.hostAndPort,
          certificate = result.certificate,
          previous = result.previous,
          isTrusting = isTrusting,
          isExpired = result.certificate.expiresAt < clock.now(),
        )
      } else {
        null
      }
    }

  init {
    viewModelScope.launch {
      val savedUrl = connector.start()
      if (savedUrl != null) {
        mutableBaseUrl.update { savedUrl.baseUrl }
        mutableProtocol.update { savedUrl.protocol }
      }
    }

    viewModelScope.launch {
      mutableConfirmResult.collect { result ->
        val navDestination = result.navDestination()
        if (navDestination != null) mutableNavDestination.send(navDestination)
      }
    }
  }

  override fun onCleared() {
    clearState()
  }

  fun clearState() {
    // Drop any unanswered permission request, so it doesn't fire when the screen comes back
    permissionCheckJob?.cancel()
    pendingUrl.update { null }
    mutablePermissionRequests.tryReceive()
    mutableIsLoading.reset()
    mutableConfirmResult.reset()
    isCertificateSheetOpen.reset()
    isTrustingCertificate.reset()
  }

  fun onEnterUrl(url: String) {
    log.v { "onUrlEntered $url" }
    mutableBaseUrl.update { url }
    mutableConfirmResult.update { null }
  }

  fun onClickTryDemo() {
    log.v { "onClickTryDemo" }
    mutableConfirmResult.reset()
    mutableIsLoading.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        demoBudget.open()
        mutableNavDestination.send(ToDemo)
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed opening demo budget" }
          mutableConfirmResult.update { ConfirmResult.Failed(reason = e.requireMessage()) }
        }
        .finally { mutableIsLoading.update { false } }
    }
  }

  fun onSelectProtocol(protocol: Protocol) {
    log.v { "onProtocolSelected $protocol" }
    mutableProtocol.update { protocol }
  }

  fun onClickConfirm() {
    log.v { "onClickConfirm" }
    mutableConfirmResult.reset()
    mutableIsLoading.update { true }
    val url = ServerUrl(mutableProtocol.value, mutableBaseUrl.value)
    permissionCheckJob = viewModelScope.launch {
      if (connector.isPermissionMissingFor(url)) {
        pendingUrl.update { url }
        mutablePermissionRequests.send(Unit)
      } else {
        // Not a child, so clearState doesn't cancel a connection in progress
        viewModelScope.launch { connect(url, isPermissionMissing = false) }
      }
    }
  }

  // Connects either way: the address check can be wrong, and a denial just means it'll fail
  fun onLocalNetworkPermissionResult(isGranted: Boolean) {
    log.v { "onLocalNetworkPermissionResult $isGranted" }
    val url = pendingUrl.getAndUpdate { null }
    if (url == null) {
      log.w { "No pending URL for permission result" }
      mutableIsLoading.update { false }
      return
    }
    viewModelScope.launch { connect(url, isPermissionMissing = true) }
  }

  private suspend fun connect(url: ServerUrl, isPermissionMissing: Boolean) {
    onConfirmResult(connector.connect(url, isPermissionMissing))
    mutableIsLoading.update { false }
  }

  private fun onConfirmResult(result: ConfirmResult) {
    mutableConfirmResult.update { result }
    if (result is UntrustedCertificate) isCertificateSheetOpen.update { true }
  }

  fun onClickAbout() {
    mutableNavDestination.trySend(ToAbout)
  }

  fun onClickTrustCertificate() {
    log.v { "onClickTrustCertificate" }
    val result = mutableConfirmResult.value as? UntrustedCertificate ?: return
    if (isTrustingCertificate.value) return
    isTrustingCertificate.update { true }
    mutableIsLoading.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        onConfirmResult(connector.trustAndConnect(result))
        mutableIsLoading.update { false }
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed trusting certificate for ${result.hostAndPort}" }
          mutableIsLoading.update { false }
          mutableConfirmResult.update { ConfirmResult.Failed(reason = e.requireMessage()) }
        }
        .finally {
          isTrustingCertificate.update { false }
          if (mutableConfirmResult.value !is UntrustedCertificate) {
            isCertificateSheetOpen.update { false }
          }
        }
    }
  }

  fun onDismissCertificate() {
    log.v { "onDismissCertificate" }
    if (!isTrustingCertificate.value) isCertificateSheetOpen.update { false }
  }

  fun onClickViewCertificate() {
    log.v { "onClickViewCertificate" }
    if (mutableConfirmResult.value is UntrustedCertificate) isCertificateSheetOpen.update { true }
  }

  private fun ConfirmResult?.navDestination(): NavDestination? =
    when (this) {
      null -> null
      is Failed -> null
      LocalNetworkBlocked -> null
      is UntrustedCertificate -> null
      is Succeeded -> if (isBootstrapped) ToLogin else ToBootstrap
    }

  private companion object {
    const val TAG = "ServerUrlViewModel"
  }
}

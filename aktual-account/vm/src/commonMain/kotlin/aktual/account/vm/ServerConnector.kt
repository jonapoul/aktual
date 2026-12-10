package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.model.account.NeedsBootstrapResponse
import aktual.core.model.ServerUrl
import aktual.core.tls.RejectedCertificates
import aktual.core.tls.TrustedCertificates
import aktual.core.tls.hostAndPort
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.LocalNetworkPermission
import aktual.core.utils.isMissingFor
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.RunLevelController
import aktual.di.ServerChosenScope
import aktual.log
import aktual.prefs.AppPreferences
import aktual.prefs.delete
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.withContext

@Inject
internal class ServerConnector(
  private val contexts: CoroutineContexts,
  private val preferences: AppPreferences,
  private val runLevelController: RunLevelController,
  private val localNetworkPermission: LocalNetworkPermission,
  private val trustedCertificates: TrustedCertificates,
  private val rejectedCertificates: RejectedCertificates,
) {
  // Logs out, and returns the URL saved last time
  suspend fun start(): ServerUrl? {
    val savedUrl = preferences.serverUrl.get()
    preferences.token.delete()
    return savedUrl
  }

  suspend fun isPermissionMissingFor(url: ServerUrl): Boolean =
    localNetworkPermission.isMissingFor(url)

  // isPermissionMissing is what the check before connecting found, so a failure doesn't resolve
  // the host again
  suspend fun connect(url: ServerUrl, isPermissionMissing: Boolean): ConfirmResult {
    if (url != preferences.serverUrl.get()) {
      preferences.token.delete()
    }

    // Only a refusal from this attempt should prompt
    url.hostAndPort?.let(rejectedCertificates::clear)

    val serverChosenGraph = runLevelController.onServerChosen(url)
    preferences.serverUrl.set(url)
    val accountApi = (serverChosenGraph as AccountApiAccessor).accountApi
    return checkIfNeedsBootstrap(url, accountApi, isPermissionMissing)
  }

  suspend fun trustAndConnect(result: ConfirmResult.UntrustedCertificate): ConfirmResult {
    trustedCertificates.trust(result.hostAndPort, result.certificate)
    return connect(result.url, isPermissionMissing = false)
  }

  private suspend fun checkIfNeedsBootstrap(
    url: ServerUrl,
    accountApi: AccountApi,
    isPermissionMissing: Boolean,
  ): ConfirmResult = runSuspendCatching {
    checkBootstrap(url, accountApi)
  }
    .getOrElse { e -> onBootstrapCheckFailed(e, url, isPermissionMissing) }

  private suspend fun checkBootstrap(url: ServerUrl, accountApi: AccountApi): ConfirmResult {
    log.v { "checkIfNeedsBootstrap $url" }

    val response =
      try {
        withContext(contexts.io) { accountApi.needsBootstrap() }
      } catch (e: ResponseException) {
        log.e(e) { "HTTP failure checking bootstrap for $url" }
        e.response.body<NeedsBootstrapResponse.Failure>()
      }

    log.v { "response = $response" }
    return when (response) {
      is Success -> ConfirmResult.Succeeded(isBootstrapped = response.data.bootstrapped)
      is Failure -> ConfirmResult.Failed(reason = response.reason.reason)
    }
  }

  private suspend fun onBootstrapCheckFailed(
    e: Throwable,
    url: ServerUrl,
    isPermissionMissing: Boolean,
  ): ConfirmResult {
    log.w(e) { "Failed checking bootstrap for $url" }

    preferences.serverUrl.delete()

    val hostAndPort = url.hostAndPort
    val rejected = hostAndPort?.let(rejectedCertificates::get)
    return when {
      hostAndPort != null && rejected != null ->
        ConfirmResult.UntrustedCertificate(
          url = url,
          hostAndPort = hostAndPort,
          certificate = rejected,
          previous = trustedCertificates[hostAndPort],
        )
      isPermissionMissing && !localNetworkPermission.isGranted() -> LocalNetworkBlocked
      else -> ConfirmResult.Failed(reason = e.requireMessage())
    }
  }
}

// The server-chosen graph is created after this class is injected, so its AccountApi is fetched
// from the graph
@ContributesTo(ServerChosenScope::class)
interface AccountApiAccessor {
  val accountApi: AccountApi
}

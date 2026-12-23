package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.model.account.BootstrapRequest
import aktual.api.model.account.BootstrapResponse
import aktual.core.model.Password
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.isNetworkError
import aktual.core.utils.runSuspendCatching
import aktual.di.ServerChosenScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.withContext

// Sets the first password on a new server
fun interface ServerBootstrapper {
  // Null if it worked, which also logs in
  suspend fun submit(password: Password): BootstrapState.Failure?
}

@ContributesBinding(ServerChosenScope::class)
class ServerBootstrapperImpl
internal constructor(
  private val accountApi: AccountApi,
  private val loginRequester: LoginRequester,
  private val contexts: CoroutineContexts,
) : ServerBootstrapper {
  override suspend fun submit(password: Password): BootstrapState.Failure? = runSuspendCatching {
    bootstrap(password)
  }
    .getOrElse { e ->
      log.e(TAG, e) { "Failed bootstrapping" }
      if (e.isNetworkError()) NetworkFailure else OtherFailure
    }

  private suspend fun bootstrap(password: Password): BootstrapState.Failure? {
    val response =
      try {
        withContext(contexts.io) { accountApi.bootstrap(BootstrapRequest(password)) }
      } catch (e: ResponseException) {
        log.e(TAG, e) { "HTTP failure bootstrapping: status=${e.response.status}" }
        e.response.body<BootstrapResponse.Failure>()
      }

    return when (response) {
      is Success -> {
        loginRequester.onValidToken(response.data.token)
        null
      }
      is Failure ->
        when (response.reason) {
          AlreadyBootstrapped -> AlreadyBootstrapped
          InvalidPassword -> InvalidPassword
          TooManyRequests -> TooManyRequests
          else -> OtherFailure
        }
    }
  }

  private companion object {
    const val TAG = "ServerBootstrapper"
  }
}

package aktual.users.domain

import aktual.api.client.AccountApi
import aktual.core.model.PingStateHolder
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.runCatchingCancellable
import aktual.di.Closeable
import aktual.di.Initializable
import aktual.di.LoggedInCoroutineScope
import aktual.di.LoggedInScope
import aktual.log
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SingleIn(LoggedInScope::class)
@ContributesIntoSet(LoggedInScope::class, binding<@ForScope(LoggedInScope::class) Initializable>())
@ContributesIntoSet(LoggedInScope::class, binding<@ForScope(LoggedInScope::class) Closeable>())
class CurrentUserLoader
internal constructor(
  private val scope: LoggedInCoroutineScope,
  private val accountApi: AccountApi,
  private val token: Token,
  private val holder: CurrentUserHolder,
  private val pingState: PingStateHolder,
  private val contexts: CoroutineContexts,
) : Initializable, Closeable {
  private var loaded: CurrentUser? = null

  override fun initialize() {
    // API keys aren't users
    if (token.isApiKey) return

    // The app can start logged in while offline, so retry whenever the server comes back
    scope.launch { pingState.first { state -> state == Success && load() } }
  }

  override fun close() {
    // A new login may already have replaced it
    holder.update { current -> if (current === loaded) null else current }
  }

  private suspend fun load(): Boolean {
    val user =
      runCatchingCancellable(
        attempt = { withContext(contexts.io) { fetch() } },
        onFailure = { e ->
          log.w(e) { "Failed fetching the current user" }
          null
        },
      ) ?: return false

    loaded = user
    holder.update { user }
    return true
  }

  private suspend fun fetch(): CurrentUser? {
    val data =
      when (val response = accountApi.validate(token)) {
        is Failure -> {
          log.w { "Failed validating token: ${response.reason}" }
          return null
        }

        is Success -> response.data
      }

    return CurrentUser(
      userId = data.userId ?: return null,
      userName = data.userName,
      displayName = data.displayName,
      role = data.permission ?: Unknown,
      isMultiUser = accountApi.needsBootstrap().data.isMultiUser,
      passwordNeedsUpgrade = data.passwordNeedsUpgrade,
    )
  }
}

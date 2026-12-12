package aktual.core.connection

import aktual.api.client.BaseApi
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.ForegroundStateHolder
import aktual.core.model.PingStateHolder
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.LoopController
import aktual.core.utils.runSuspendCatching
import aktual.di.ServerChosenCoroutineScope
import aktual.di.ServerChosenScope
import aktual.log
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.OnGraphClose
import dev.zacsweers.metro.OnGraphInit
import dev.zacsweers.metro.SingleIn
import io.ktor.client.plugins.ResponseException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Inject
@SingleIn(ServerChosenScope::class)
class ServerVersionFetcher(
  private val scope: ServerChosenCoroutineScope,
  private val contexts: CoroutineContexts,
  private val baseApi: BaseApi,
  private val versionsStateHolder: AktualVersionsStateHolder,
  private val loopController: LoopController,
  private val pingStateHolder: PingStateHolder,
  private val foregroundState: ForegroundStateHolder,
) {
  private var job: Job? = null

  fun initialize() {
    log.v { "initialize" }
    job = scope.launch {
      // Fetched again on resume, in case the server was updated while the app was in the
      // background
      combine(pingStateHolder, foregroundState, ::Pair).collectLatest { (state, isForeground) ->
        log.v(TAG) { "ServerVersionFetcher collected $state, foreground=$isForeground" }
        when {
          state != Success -> versionsStateHolder.set(null)
          isForeground -> fetchVersionUntilSuccess()
        }
      }
    }
  }

  fun close() {
    log.v { "close" }
    job?.cancel()
    job = null
  }

  private suspend fun fetchVersionUntilSuccess() {
    while (loopController.shouldLoop()) {
      log.v { "fetchVersion" }
      runSuspendCatching(::fetchVersion)
        .onSuccess { break }
        .onFailure { e ->
          if (e is ResponseException) {
            log.w(e) { "HTTP failure fetching server info" }
          } else {
            log.w(e) { "Failed fetching server info" }
          }
          delay(RETRY_DELAY)
        }
    }
  }

  private suspend fun fetchVersion() {
    val response = withContext(contexts.io) { baseApi.fetchInfo() }
    log.v { "Fetched %s".format(response) }
    versionsStateHolder.set(response.build.version)
  }

  private companion object {
    const val TAG = "ServerVersionFetcher"

    val RETRY_DELAY = 3.seconds
  }

  @ContributesTo(ServerChosenScope::class)
  interface Lifecycle {
    @OnGraphInit fun initServerVersionFetcher(fetcher: ServerVersionFetcher) = fetcher.initialize()

    @OnGraphClose fun closeServerVersionFetcher(fetcher: ServerVersionFetcher) = fetcher.close()
  }
}

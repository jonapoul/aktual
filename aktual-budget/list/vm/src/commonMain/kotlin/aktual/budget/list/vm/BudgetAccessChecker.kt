package aktual.budget.list.vm

import aktual.api.client.SyncApi
import aktual.budget.model.BudgetId
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.runCatchingCancellable
import aktual.log
import dev.zacsweers.metro.Inject
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode.Companion.Forbidden
import kotlinx.coroutines.withContext

/**
 * The server's file list leaves out budgets the user can't open, so it can't tell those apart from
 * deleted ones. This asks about a single file: the server refuses with a 403 when the user has no
 * access, e.g. when another user downloaded it to this device.
 */
@Inject
class BudgetAccessChecker
internal constructor(
  private val token: Token,
  private val syncApi: SyncApi,
  private val contexts: CoroutineContexts,
) {
  suspend fun isDenied(cloudFileId: BudgetId): Boolean =
    runCatchingCancellable(
      attempt = {
        withContext(contexts.io) { syncApi.fetchUserFileInfo(token, cloudFileId) }
        false
      },
      onFailure = { e ->
        val denied = e is ResponseException && e.response.status == Forbidden
        log.d(e) { "Access check for $cloudFileId failed, denied = $denied" }
        denied
      },
    )
}

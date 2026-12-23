package aktual.budget.list.vm

import aktual.api.client.SyncApi
import aktual.api.model.sync.ListUserFilesResponse
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.isNetworkError
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.log
import dev.zacsweers.metro.Inject
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.JsonConvertException
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withContext

@Inject
class BudgetListFetcher
internal constructor(private val syncApi: SyncApi, private val contexts: CoroutineContexts) {
  suspend fun fetchBudgets(token: Token): FetchBudgetsResult = runSuspendCatching {
    fetch(token)
  }
    .getOrElse { e -> e.toFailure() }

  private suspend fun fetch(token: Token): FetchBudgetsResult {
    val response = withContext(contexts.io) { syncApi.fetchUserFiles(token) }
    val result = FetchBudgetsResult.Success(response.data.toImmutableList())
    log.d { "Fetched budgets: $result" }
    return result
  }

  private suspend fun Throwable.toFailure(): FetchBudgetsResult =
    when (this) {
      is ResponseException -> {
        log.e(TAG, this) { "HTTP failure fetching budgets" }
        parseResponseException(this)
      }
      is JsonConvertException -> {
        log.e(TAG, this) { "JSON failure fetching budgets" }
        FetchBudgetsResult.InvalidResponse(requireMessage())
      }
      else if isNetworkError() -> {
        log.e(TAG, this) { "Network failure fetching budgets" }
        FetchBudgetsResult.NetworkFailure(requireMessage())
      }
      else -> {
        log.e(TAG, this) { "Failed fetching budgets" }
        FetchBudgetsResult.OtherFailure(requireMessage())
      }
    }

  private suspend fun parseResponseException(e: ResponseException): FetchBudgetsResult =
    try {
      val body = e.response.body<ListUserFilesResponse.Failure>()
      FetchBudgetsResult.FailureResponse(body.reason)
    } catch (e: JsonConvertException) {
      FetchBudgetsResult.OtherFailure(e.requireMessage())
    }

  private companion object {
    const val TAG = "BudgetListFetcher"
  }
}

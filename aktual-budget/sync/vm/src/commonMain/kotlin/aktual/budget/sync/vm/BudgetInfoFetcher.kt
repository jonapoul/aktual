package aktual.budget.sync.vm

import aktual.api.client.SyncApi
import aktual.api.model.account.FailureReason
import aktual.api.model.sync.GetUserFileInfoResponse
import aktual.api.model.sync.UserFile
import aktual.budget.model.BudgetId
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.isNetworkError
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.log
import dev.zacsweers.metro.Inject
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.withContext

@Inject
class BudgetInfoFetcher
internal constructor(
  private val token: Token,
  private val syncApi: SyncApi,
  private val contexts: CoroutineContexts,
) {
  sealed interface Result {
    data class Success(val userFile: UserFile) : Result

    sealed interface Failure : Result {
      val reason: String
    }

    data class IOFailure(override val reason: String) : Failure

    data class HttpFailure(val failureReason: FailureReason) : Failure {
      override val reason: String
        get() = failureReason.reason
    }
  }

  suspend fun fetch(budgetId: BudgetId): Result {
    log.d { "Fetching UserFile for budgetId=$budgetId" }

    val response = runSuspendCatching {
      withContext(contexts.io) { syncApi.fetchUserFileInfo(token, budgetId) }
    }
      .getOrElse { e ->
        return e.toFailure(budgetId)
      }

    log.v { "Fetched UserFile for $budgetId: ${response.data}" }
    return Result.Success(response.data)
  }

  private suspend fun Throwable.toFailure(budgetId: BudgetId): Result =
    when (this) {
      is ResponseException -> {
        log.e(TAG) { "Failed fetching UserFile for $budgetId! Response = $response" }
        parseFailure()
      }

      else if isNetworkError() -> {
        log.e(TAG, this) { "Failed fetching UserFile of $budgetId" }
        Result.IOFailure(requireMessage())
      }

      else -> throw this
    }

  // The body isn't always JSON, e.g. a 403 comes back as HTML
  private suspend fun ResponseException.parseFailure(): Result = runSuspendCatching {
    Result.HttpFailure(response.body<GetUserFileInfoResponse.Failure>().reason)
  }
    .getOrElse { Result.HttpFailure(FailureReason("http-${response.status.value}")) }

  private companion object {
    const val TAG = "BudgetInfoFetcher"
  }
}

package aktual.budget.sync.vm

import aktual.api.client.SyncApi
import aktual.api.client.SyncDownloadState
import aktual.budget.model.BudgetId
import aktual.budget.sync.vm.DownloadState.Done
import aktual.budget.sync.vm.DownloadState.Failure
import aktual.budget.sync.vm.DownloadState.InProgress
import aktual.budget.utils.BudgetFiles
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.bytes
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.isNetworkError
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.log
import dev.zacsweers.metro.Inject
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

@Inject
class BudgetFileDownloader
internal constructor(
  private val contexts: CoroutineContexts,
  private val budgetFiles: BudgetFiles,
  private val syncApi: SyncApi,
  private val token: Token,
  private val server: ServerUrl,
) {
  fun download(budgetId: BudgetId): Flow<DownloadState> = flow {
    emitState(budgetId)
  }
    .flowOn(contexts.io)

  private suspend fun FlowCollector<DownloadState>.emitState(id: BudgetId) {
    runSuspendCatching { downloadFile(id) }.onFailure { e -> onFailed(id, e) }
  }

  private suspend fun FlowCollector<DownloadState>.downloadFile(id: BudgetId) {
    val destinationPath = budgetFiles.encryptedZip(id, mkdirs = true)
    emit(InProgress(Zero, Zero))
    syncApi.downloadUserFile(token, id, destinationPath).collect { state ->
      when (state) {
        is SyncDownloadState.InProgress -> emit(InProgress(state))
        is SyncDownloadState.Done -> emit(Done(state))
      }
    }
  }

  private suspend fun FlowCollector<DownloadState>.onFailed(id: BudgetId, e: Throwable) {
    when (e) {
      is ResponseException -> {
        log.e(TAG, e) { "HTTP failure downloading $id" }
        deleteDir(id)
        with(e.response.status) { emit(Failure.Http(value, description, Zero)) }
      }

      else if e.isNetworkError() -> {
        log.e(TAG, e) { "Failed fetching initial download request for $id" }
        deleteDir(id)
        emit(Failure.IO(e.requireMessage(), Zero))
      }

      else -> throw e
    }
  }

  private fun InProgress(state: SyncDownloadState.InProgress) =
    InProgress(read = state.bytesSentTotal.bytes, total = state.contentLength.bytes)

  private fun Done(state: SyncDownloadState.Done) =
    Done(path = state.path, total = state.contentLength.bytes)

  private fun deleteDir(id: BudgetId) {
    with(budgetFiles) {
      val dir = directory(id, server)
      fileSystem.deleteRecursively(dir)
    }
  }

  private companion object {
    const val TAG = "BudgetFileDownloader"
  }
}

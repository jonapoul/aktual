package aktual.api.client

import aktual.api.model.account.FailureReason
import aktual.budget.model.BudgetId
import aktual.budget.model.SyncResponse
import kotlin.coroutines.ExperimentalStdlibCoroutineSupportApi
import kotlin.coroutines.debug.StackTraceRecoverable
import okio.ByteString

interface BudgetSyncApi {
  // Throws SyncRejectedException if the server refuses the sync request
  suspend fun syncBudget(requestBody: ByteString): SyncResponse

  suspend fun renameBudget(id: BudgetId, name: String)

  // Uploads a zip of the budget, returning its group ID. Throws UploadRejectedException if the
  // server refuses it
  suspend fun uploadBudget(id: BudgetId, name: String, groupId: String?, zip: ByteArray): String
}

// The sync server rejected the messages with a 400, keeping none of them. See
// packages/sync-server/src/sync-simple.js upstream
@OptIn(ExperimentalStdlibCoroutineSupportApi::class)
class SyncRejectedException(val reason: FailureReason, cause: Throwable? = null) :
  Exception("Sync rejected: ${reason.reason}", cause),
  StackTraceRecoverable<SyncRejectedException> {
  // A message was timestamped too far ahead of the server's clock
  val isClockDrift: Boolean
    get() = reason == ClockDrift

  // The budget was deleted from the server, or never existed there
  val isFileNotFound: Boolean
    get() = reason == FileNotFound

  override fun copyForStackTraceRecovery() = SyncRejectedException(reason, cause = this)
}

// See the upload-user-file handler in packages/sync-server/src/app-sync.ts upstream
@OptIn(ExperimentalStdlibCoroutineSupportApi::class)
class UploadRejectedException(val reason: FailureReason, cause: Throwable? = null) :
  Exception("Upload rejected: ${reason.reason}", cause),
  StackTraceRecoverable<UploadRejectedException> {
  override fun copyForStackTraceRecovery() = UploadRejectedException(reason, cause = this)
}

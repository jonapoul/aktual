package aktual.api.client

import aktual.api.model.account.FailureReason
import aktual.api.model.sync.EncryptMeta
import aktual.budget.model.BudgetId
import aktual.budget.model.SyncResponse
import aktual.core.model.KeyId
import kotlin.coroutines.ExperimentalStdlibCoroutineSupportApi
import kotlin.coroutines.debug.StackTraceRecoverable
import okio.ByteString

interface BudgetSyncApi {
  // Throws SyncRejectedException if the server refuses the sync request
  suspend fun syncBudget(requestBody: ByteString): SyncResponse

  suspend fun renameBudget(id: BudgetId, name: String)

  // Uploads a zip of the budget, returning its group ID. Pass meta when the zip is encrypted.
  // Throws UploadRejectedException if the server refuses it
  suspend fun uploadBudget(
    id: BudgetId,
    name: String,
    groupId: String?,
    zip: ByteArray,
    meta: EncryptMeta? = null,
  ): String

  // The ID of the key the server encrypts the budget with, or null if it isn't encrypted
  suspend fun fetchKeyId(id: BudgetId): KeyId?

  // Drops the budget's sync history on the server. Throws ResetRejectedException if the server
  // refuses it
  suspend fun resetBudget(id: BudgetId)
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

// See the reset-user-file handler in packages/sync-server/src/app-sync.ts upstream
@OptIn(ExperimentalStdlibCoroutineSupportApi::class)
class ResetRejectedException(val reason: FailureReason, cause: Throwable? = null) :
  Exception("Reset rejected: ${reason.reason}", cause),
  StackTraceRecoverable<ResetRejectedException> {
  override fun copyForStackTraceRecovery() = ResetRejectedException(reason, cause = this)
}

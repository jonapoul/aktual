package aktual.budget.sync.domain

import okio.IOException

internal sealed interface SyncResult {
  value class Success(val affectedTables: Set<String>) : SyncResult

  sealed interface Failure : SyncResult

  value class NetworkError(val cause: IOException) : Failure

  value object OutOfSyncError : Failure

  value object ClockDriftError : Failure

  value object FileNotFoundError : Failure

  value class MissingPrefError(val missingGroupId: Boolean, val missingBudgetId: Boolean) : Failure

  value class OtherError(val cause: Throwable? = null) : Failure
}

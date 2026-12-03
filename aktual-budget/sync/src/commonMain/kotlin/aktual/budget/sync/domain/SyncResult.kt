package aktual.budget.sync.domain

import okio.IOException

internal sealed interface SyncResult {
  data class Success(val affectedTables: Set<String>) : SyncResult

  sealed interface Failure : SyncResult

  data class NetworkError(val cause: IOException) : Failure

  data object OutOfSyncError : Failure

  data object ClockDriftError : Failure

  data object FileNotFoundError : Failure

  data class MissingPrefError(val missingGroupId: Boolean, val missingBudgetId: Boolean) : Failure

  data class OtherError(val cause: Throwable? = null) : Failure
}

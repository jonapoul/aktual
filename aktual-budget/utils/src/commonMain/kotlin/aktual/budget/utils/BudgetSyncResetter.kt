package aktual.budget.utils

/**
 * Starts the open budget's sync history again: drops it on the server and here, then uploads the
 * budget as the copy other devices download.
 */
fun interface BudgetSyncResetter {
  suspend fun reset(): ResetSyncResult
}

sealed interface ResetSyncResult {
  // droppedMessages is true when changes from other devices that couldn't be applied yet were lost
  @JvmInline value class Success(val droppedMessages: Boolean) : ResetSyncResult

  sealed interface Failure : ResetSyncResult

  // The budget isn't on a server
  value object NoServer : Failure

  value object Unreachable : Failure

  // The server's key differs from the one this device encrypts with
  value object FileHasNewKey : Failure

  @JvmInline value class Rejected(val reason: String) : Failure

  // The sync history is already gone at this point, so the reset needs running again
  @JvmInline value class UploadFailed(val failure: UploadResult.Failure) : Failure
}

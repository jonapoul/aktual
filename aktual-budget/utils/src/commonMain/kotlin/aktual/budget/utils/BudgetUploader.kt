package aktual.budget.utils

/** Uploads the open budget to the server, so it syncs from then on. */
fun interface BudgetUploader {
  suspend fun upload(): UploadResult
}

sealed interface UploadResult {
  data object Success : UploadResult

  sealed interface Failure : UploadResult

  // The budget was opened without a server
  data object NoServer : Failure

  // The budget is encrypted with a key this device doesn't have
  data object MissingKey : Failure

  data object EncryptFailed : Failure

  @JvmInline value class Rejected(val reason: String) : Failure

  data object Unreachable : Failure
}

package aktual.budget.encryption

import aktual.budget.model.BudgetId
import okio.Buffer
import okio.Path

// Adapted from packages/loot-core/src/server/encryption/encryption-internals.ts

fun interface FileDecrypter {
  suspend operator fun invoke(id: BudgetId, meta: Meta, filePath: Path): DecryptResult
}

fun interface BufferDecrypter {
  suspend operator fun invoke(meta: Meta, buffer: Buffer): DecryptResult
}

sealed interface DecryptResult {
  sealed interface Success : DecryptResult

  value class DecryptedBuffer(val buffer: Buffer) : Success

  value class DecryptedFile(val path: Path) : Success

  value class NotNeeded(val path: Path) : Success

  sealed interface Failure : DecryptResult

  value object FailedFetchingKey : Failure

  value object MissingKey : Failure

  value class UnknownAlgorithm(val algorithm: String) : Failure

  value class OtherFailure(val message: String) : Failure
}

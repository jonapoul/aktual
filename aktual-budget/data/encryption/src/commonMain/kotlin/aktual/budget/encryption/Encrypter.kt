package aktual.budget.encryption

import aktual.budget.model.BudgetId
import aktual.core.model.KeyId
import okio.Buffer
import okio.Path

// Adapted from packages/loot-core/src/server/encryption/encryption-internals.ts

fun interface FileEncrypter {
  suspend operator fun invoke(id: BudgetId, keyId: KeyId, filePath: Path): EncryptResult
}

fun interface BufferEncrypter {
  suspend operator fun invoke(keyId: KeyId, buffer: Buffer): EncryptResult
}

sealed interface EncryptResult {
  sealed interface Success : EncryptResult {
    val meta: Meta
  }

  value class EncryptedBuffer(val buffer: Buffer, override val meta: Meta) : Success

  value class EncryptedFile(val path: Path, override val meta: Meta) : Success

  sealed interface Failure : EncryptResult

  value object MissingKey : Failure

  value class UnknownAlgorithm(val algorithm: String) : Failure

  value class OtherFailure(val message: String) : Failure
}

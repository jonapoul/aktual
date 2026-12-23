package aktual.budget.encryption

import aktual.budget.model.BudgetId
import aktual.budget.utils.BudgetFiles
import aktual.core.model.KeyId
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.EncryptionKeys
import aktual.core.utils.requireMessage
import aktual.di.AppScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import kotlin.coroutines.debug.StackTraceRecoverable
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.toByteString
import okio.IOException
import okio.Path
import okio.Sink
import okio.Source
import okio.buffer
import okio.use

@ContributesBinding(AppScope::class)
class BufferEncrypterImpl
internal constructor(
  private val contexts: CoroutineContexts,
  private val keys: EncryptionKeys,
  private val random: Random,
) : BufferEncrypter {
  override suspend operator fun invoke(keyId: KeyId, buffer: Buffer): EncryptResult {
    log.d { "Encrypting ${buffer.size} bytes with keyId=$keyId" }
    val output = Buffer()
    return encrypt(
      contexts = contexts,
      keys = keys,
      keyId = keyId,
      random = random,
      source = buffer,
      sink = output,
      result = { meta -> EncryptResult.EncryptedBuffer(output, meta) },
    )
  }
}

@ContributesBinding(AppScope::class)
class FileEncrypterImpl
internal constructor(
  private val contexts: CoroutineContexts,
  private val keys: EncryptionKeys,
  private val random: Random,
  private val files: BudgetFiles,
) : FileEncrypter {
  override suspend fun invoke(id: BudgetId, keyId: KeyId, filePath: Path): EncryptResult {
    val encryptedPath = files.encryptedZip(id, mkdirs = true)
    log.d { "Encrypting $id from $filePath into $encryptedPath with keyId=$keyId" }
    return encrypt(
      contexts = contexts,
      keys = keys,
      keyId = keyId,
      random = random,
      source = files.fileSystem.source(filePath),
      sink = files.fileSystem.sink(encryptedPath),
      result = { meta -> EncryptResult.EncryptedFile(encryptedPath, meta) },
    )
  }
}

private suspend fun encrypt(
  keys: EncryptionKeys,
  contexts: CoroutineContexts,
  keyId: KeyId,
  random: Random,
  source: Source,
  sink: Sink,
  result: (Meta) -> EncryptResult.Success,
): EncryptResult =
  try {
    val key = keys[keyId] ?: return MissingKey
    val meta =
      withContext(contexts.io) {
        encryptToSink(key = key, keyId = keyId, random = random, source = source, sink = sink)
      }
    result(meta)
  } catch (e: UnknownAlgorithmException) {
    EncryptResult.UnknownAlgorithm(e.algorithm)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    EncryptResult.OtherFailure(e.requireMessage())
  } finally {
    if (sink !is Buffer) runCatching { sink.close() }
    if (source !is Buffer) runCatching { source.close() }
  }

@Throws(UnknownAlgorithmException::class)
internal fun encryptToSink(
  key: ByteString,
  keyId: KeyId,
  source: Source,
  sink: Sink,
  random: Random,
): Meta {
  val iv = random.nextBytes(GCM_IV_LENGTH)
  val plaintext = source.buffer().use { it.readByteArray() }
  val encrypted = aesGcmEncrypt(key.toByteArray(), iv, plaintext)
  val ciphertextSize = encrypted.size - AUTH_TAG_SIZE
  sink.buffer().use { it.write(encrypted, offset = 0, byteCount = ciphertextSize) }

  return DefaultMeta(
    keyId = keyId,
    algorithm = EXPECTED_ALGORITHM,
    iv = iv.toByteString(),
    authTag = encrypted.toByteString(offset = ciphertextSize, byteCount = AUTH_TAG_SIZE),
  )
}

private const val GCM_IV_LENGTH = 12 // 96 bits is recommended for GCM

internal const val EXPECTED_ALGORITHM = "aes-256-gcm"
internal const val AUTH_TAG_SIZE = 16 // bytes

class UnknownAlgorithmException(val algorithm: String, cause: Throwable? = null) :
  IOException(null, cause), StackTraceRecoverable<UnknownAlgorithmException> {
  override fun copyForStackTraceRecovery() = UnknownAlgorithmException(algorithm, cause = this)
}

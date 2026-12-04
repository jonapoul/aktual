package aktual.budget.encryption

import aktual.budget.model.BudgetId
import aktual.budget.utils.BudgetFiles
import aktual.core.utils.EncryptionKeys
import aktual.di.AppScope
import aktual.log
import alakazam.kotlin.CoroutineContexts
import alakazam.kotlin.requireMessage
import dev.zacsweers.metro.ContributesBinding
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.CipherSource
import okio.Path
import okio.Sink
import okio.Source
import okio.buffer
import okio.use

@ContributesBinding(AppScope::class)
class FileDecrypterImpl
internal constructor(
  private val contexts: CoroutineContexts,
  private val keys: EncryptionKeys,
  private val files: BudgetFiles,
) : FileDecrypter {
  override suspend fun invoke(id: BudgetId, meta: Meta, filePath: Path): DecryptResult {
    val decryptedPath = files.decryptedZip(id, mkdirs = true)
    log.d { "Decrypting $id from $filePath into $decryptedPath with keyId=${meta.keyId}" }
    return decrypt(
      contexts = contexts,
      keys = keys,
      meta = meta,
      source = files.fileSystem.source(filePath),
      sink = files.fileSystem.sink(decryptedPath),
      result = { DecryptResult.DecryptedFile(decryptedPath) },
    )
  }
}

@ContributesBinding(AppScope::class)
class BufferDecrypterImpl(
  private val contexts: CoroutineContexts,
  private val keys: EncryptionKeys,
) : BufferDecrypter {
  override suspend operator fun invoke(meta: Meta, buffer: Buffer): DecryptResult {
    log.d { "Decrypting ${buffer.size} bytes with keyId=${meta.keyId}" }
    val output = Buffer()
    return decrypt(
      contexts = contexts,
      keys = keys,
      meta = meta,
      source = buffer,
      sink = output,
      result = { DecryptResult.DecryptedBuffer(output) },
    )
  }
}

private suspend fun decrypt(
  keys: EncryptionKeys,
  contexts: CoroutineContexts,
  meta: Meta,
  source: Source,
  sink: Sink,
  result: () -> DecryptResult.Success,
): DecryptResult =
  try {
    val key = keys[meta.keyId] ?: return MissingKey
    withContext(contexts.io) {
      decryptToSink(
        key = key.toByteArray(),
        iv = meta.iv.toByteArray(),
        authTag = meta.authTag.toByteArray(),
        algorithm = meta.algorithm,
        source = source,
        sink = sink,
      )
    }
    result()
  } catch (e: UnknownAlgorithmException) {
    DecryptResult.UnknownAlgorithm(e.algorithm)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    DecryptResult.OtherFailure(e.requireMessage())
  } finally {
    if (sink !is Buffer) {
      runCatching { sink.close() }
    }
    if (source !is Buffer) {
      runCatching { source.close() }
    }
  }

@Throws(UnknownAlgorithmException::class)
internal fun decryptToSink(
  key: ByteArray,
  iv: ByteArray,
  authTag: ByteArray,
  algorithm: String,
  source: Source,
  sink: Sink,
) {
  val cipherTransformation =
    if (algorithm.lowercase() == EXPECTED_ALGORITHM) {
      AES_GCM_CIPHER_TRANSFORMATION
    } else {
      throw UnknownAlgorithmException(algorithm)
    }

  val cipher = Cipher.getInstance(cipherTransformation)
  val keySpec = SecretKeySpec(key, CIPHER_ALGORITHM)
  val gcmSpec = GCMParameterSpec(AUTH_TAG_LENGTH, iv)
  cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)

  val taggedSource = source + Buffer().apply { write(authTag) }

  CipherSource(taggedSource.buffer(), cipher).buffer().use { src ->
    sink.buffer().use { s -> s.writeAll(src) }
  }
}

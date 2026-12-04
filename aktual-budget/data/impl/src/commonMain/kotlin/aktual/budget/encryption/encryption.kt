package aktual.budget.encryption

import aktual.budget.model.BudgetId
import aktual.budget.utils.BudgetFiles
import aktual.core.model.KeyId
import aktual.core.utils.EncryptionKeys
import aktual.di.AppScope
import aktual.log
import alakazam.kotlin.CoroutineContexts
import alakazam.kotlin.requireMessage
import dev.zacsweers.metro.ContributesBinding
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.ExperimentalStdlibCoroutineSupportApi
import kotlin.coroutines.debug.StackTraceRecoverable
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.toByteString
import okio.CipherSink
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
    if (sink !is Buffer) {
      runCatching { sink.close() }
    }
    if (source !is Buffer) {
      runCatching { source.close() }
    }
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
  val cipher = Cipher.getInstance(AES_GCM_CIPHER_TRANSFORMATION)
  val keySpec = SecretKeySpec(key.toByteArray(), CIPHER_ALGORITHM)
  val gcmSpec = GCMParameterSpec(AUTH_TAG_LENGTH, iv)
  cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)

  // In GCM mode, the cipher appends the auth tag to the ciphertext
  val encryptedWithTag = Buffer()
  CipherSink(encryptedWithTag.buffer(), cipher).buffer().use { cipherSink ->
    source.buffer().use { src -> cipherSink.writeAll(src) }
  }

  // In GCM mode, the last AUTH_TAG_LENGTH bits are the authentication tag
  val authTagLengthBytes = AUTH_TAG_LENGTH / BITS_PER_BYTE
  val totalSize = encryptedWithTag.size
  val ciphertextSize = totalSize - authTagLengthBytes

  sink.buffer().use { s -> s.write(encryptedWithTag, ciphertextSize) }

  val authTag = ByteArray(authTagLengthBytes)
  encryptedWithTag.read(authTag)

  return DefaultMeta(
    keyId = keyId,
    algorithm = EXPECTED_ALGORITHM,
    iv = iv.toByteString(),
    authTag = authTag.toByteString(),
  )
}

private const val BITS_PER_BYTE = 8
private const val GCM_IV_LENGTH = 12 // 96 bits is recommended for GCM

internal const val EXPECTED_ALGORITHM = "aes-256-gcm"
internal const val AES_GCM_CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
internal const val AUTH_TAG_LENGTH = 128
internal const val CIPHER_ALGORITHM = "AES"

@OptIn(ExperimentalStdlibCoroutineSupportApi::class)
class UnknownAlgorithmException(val algorithm: String, cause: Throwable? = null) :
  IOException(null, cause), StackTraceRecoverable<UnknownAlgorithmException> {
  override fun copyForStackTraceRecovery() = UnknownAlgorithmException(algorithm, cause = this)
}

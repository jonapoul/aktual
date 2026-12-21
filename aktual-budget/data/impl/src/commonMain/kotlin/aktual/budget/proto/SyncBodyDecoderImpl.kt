package aktual.budget.proto

import aktual.budget.encryption.BufferDecrypter
import aktual.budget.encryption.DefaultMeta
import aktual.core.model.KeyId
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import okio.Buffer
import okio.ByteString

@ContributesBinding(AppScope::class)
class SyncBodyDecoderImpl internal constructor(private val decrypter: BufferDecrypter) :
  SyncBodyDecoder {
  override suspend fun request(bytes: ByteString): SyncRequestBody {
    val request = ProtoSyncRequest.ADAPTER.decode(bytes)
    val keyId = request.keyId.ifEmpty { null }
    return SyncRequestBody(
      fileId = request.fileId,
      groupId = request.groupId,
      keyId = keyId,
      since = request.since,
      messages = request.messages.map { it.toBodyMessage(keyId) },
    )
  }

  override suspend fun response(bytes: ByteString, keyId: String?): SyncResponseBody {
    val response = ProtoSyncResponse.ADAPTER.decode(bytes)
    return SyncResponseBody(
      merkle = response.merkle,
      messages = response.messages.map { it.toBodyMessage(keyId) },
    )
  }

  private suspend fun ProtoMessageEnvelope.toBodyMessage(keyId: String?): SyncBodyMessage {
    val plain = if (isEncrypted) decrypt(content, keyId) else content
    if (plain == null) {
      return SyncBodyMessage.Encrypted(timestamp, content.size.toLong())
    }
    val message = ProtoMessage.ADAPTER.decode(plain)
    return SyncBodyMessage.Plain(
      timestamp = timestamp,
      dataset = message.dataset,
      row = message.row,
      column = message.column,
      value = message.value_,
    )
  }

  // Null when the key isn't on this device, or the data doesn't decrypt
  private suspend fun decrypt(content: ByteString, keyId: String?): ByteString? =
    runSuspendCatching {
      decryptOrThrow(content, keyId)
    }
    .getOrNull()

  private suspend fun decryptOrThrow(content: ByteString, keyId: String?): ByteString? {
    val data = ProtoEncryptedData.ADAPTER.decode(content)
    val meta = DefaultMeta(keyId?.let(::KeyId), ALGORITHM, data.iv, data.authTag)
    val result = decrypter(meta, Buffer().write(data.data_))
    return if (result is DecryptedBuffer) result.buffer.readByteString() else null
  }

  private companion object {
    const val ALGORITHM = "aes-256-gcm"
  }
}

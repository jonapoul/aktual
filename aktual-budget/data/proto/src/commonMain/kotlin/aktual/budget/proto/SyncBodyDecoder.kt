package aktual.budget.proto

import okio.ByteString

/**
 * Decodes raw `/sync/sync` bodies for display, e.g. in recorded API calls. Messages it can't
 * decrypt come back as [SyncBodyMessage.Encrypted] rather than failing.
 */
interface SyncBodyDecoder {
  suspend fun request(bytes: ByteString): SyncRequestBody

  // keyId comes from the matching request, since responses don't carry one
  suspend fun response(bytes: ByteString, keyId: String?): SyncResponseBody
}

data class SyncRequestBody(
  val fileId: String,
  val groupId: String,
  val keyId: String?,
  val since: String,
  val messages: List<SyncBodyMessage>,
)

data class SyncResponseBody(val merkle: String, val messages: List<SyncBodyMessage>)

sealed interface SyncBodyMessage {
  val timestamp: String

  data class Plain(
    override val timestamp: String,
    val dataset: String,
    val row: String,
    val column: String,
    val value: String,
  ) : SyncBodyMessage

  data class Encrypted(override val timestamp: String, val size: Long) : SyncBodyMessage
}

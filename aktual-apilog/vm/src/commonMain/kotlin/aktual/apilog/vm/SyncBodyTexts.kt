package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiCall
import aktual.apilog.isSyncPath
import aktual.budget.proto.SyncBodyDecoder
import aktual.budget.proto.SyncBodyMessage
import aktual.budget.proto.SyncRequestBody
import aktual.budget.proto.SyncResponseBody
import aktual.core.model.bytes
import aktual.core.utils.runSuspendCatching
import okio.ByteString

/** Readable text for both bodies of a `/sync/sync` call, or nulls for any other call. */
internal data class SyncBodyTexts(val request: String?, val response: String?)

internal suspend fun SyncBodyDecoder.texts(call: ApiCall): SyncBodyTexts {
  if (!isSyncPath(call.endpoint)) return SyncBodyTexts(null, null)
  val request =
    call.request.body.decodable()?.let { bytes ->
      runSuspendCatching { request(bytes) }.getOrNull()
    }
  val response =
    call.response?.body.decodable()?.let { bytes ->
      runSuspendCatching { response(bytes, request?.keyId) }.getOrNull()
    }
  return SyncBodyTexts(request?.toText(), response?.toText())
}

// A cut-short protobuf body won't parse
private fun ApiBody?.decodable(): ByteString? = this?.bytes?.takeIf { !truncated && it.size > 0 }

internal fun SyncRequestBody.toText(): String = buildString {
  appendLine("File ID: $fileId")
  appendLine("Group ID: $groupId")
  appendLine("Key ID: ${keyId ?: "none"}")
  appendLine("Since: $since")
  appendMessages(messages)
}

internal fun SyncResponseBody.toText(): String = buildString {
  appendLine("Merkle: $merkle")
  appendMessages(messages)
}

private fun StringBuilder.appendMessages(messages: List<SyncBodyMessage>) {
  append("Messages: ${messages.size}")
  for (message in messages) {
    appendLine()
    appendLine()
    appendLine(message.timestamp)
    when (message) {
      is Plain -> {
        appendLine("  dataset: ${message.dataset}")
        appendLine("  row: ${message.row}")
        appendLine("  column: ${message.column}")
        append("  value: ${message.value}")
      }
      is Encrypted -> append("  encrypted, ${message.size.bytes}")
    }
  }
}

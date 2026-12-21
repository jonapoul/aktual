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

/**
 * Both bodies of a `/sync/sync` call decoded from protobuf, or nulls for any other call. They hold
 * budget data, so [toText] hides values and IDs unless they're revealed.
 */
internal data class DecodedSync(val request: SyncRequestBody?, val response: SyncResponseBody?) {
  val isEmpty: Boolean
    get() = request == null && response == null
}

internal suspend fun SyncBodyDecoder.decode(call: ApiCall): DecodedSync {
  if (!isSyncPath(call.endpoint)) return DecodedSync(null, null)
  val request =
    call.request.body.decodable()?.let { bytes ->
      runSuspendCatching { request(bytes) }.getOrNull()
    }
  val response =
    call.response?.body.decodable()?.let { bytes ->
      runSuspendCatching { response(bytes, request?.keyId) }.getOrNull()
    }
  return DecodedSync(request, response)
}

// A cut-short protobuf body won't parse
private fun ApiBody?.decodable(): ByteString? = this?.bytes?.takeIf { !truncated && it.size > 0 }

internal const val Hidden = "[hidden]"

internal fun SyncRequestBody.toText(reveal: Boolean = false): String = buildString {
  appendLine("File ID: ${fileId.hiddenUnless(reveal)}")
  appendLine("Group ID: ${groupId.hiddenUnless(reveal)}")
  appendLine("Key ID: ${keyId?.hiddenUnless(reveal) ?: "none"}")
  appendLine("Since: $since")
  appendMessages(messages, reveal)
}

internal fun SyncResponseBody.toText(reveal: Boolean = false): String = buildString {
  appendLine("Merkle: $merkle")
  appendMessages(messages, reveal)
}

private fun String.hiddenUnless(reveal: Boolean) = if (reveal) this else Hidden

private fun StringBuilder.appendMessages(messages: List<SyncBodyMessage>, reveal: Boolean) {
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
        append("  value: ${message.value.hiddenUnless(reveal)}")
      }
      is Encrypted -> append("  encrypted, ${message.size.bytes}")
    }
  }
}

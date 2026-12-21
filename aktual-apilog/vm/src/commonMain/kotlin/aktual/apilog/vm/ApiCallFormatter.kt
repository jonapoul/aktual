package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiCall
import aktual.apilog.ApiMessage
import aktual.core.model.bytes
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

internal object ApiCallFormatter {
  private val PrettyJson = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
  }

  // curl sets these itself, and a recorded length won't match a changed body
  private val CurlSetHeaders = setOf("content-length", "host")

  // decoded replaces a binary body that's been turned into readable text, like sync protobuf
  fun message(
    message: ApiMessage,
    decoded: String? = null,
    copyable: Boolean = true,
  ): ApiMessageDetails =
    ApiMessageDetails(
      headers = message.headers.toImmutableList(),
      contentType = message.contentType,
      body =
        decoded?.let { decodedBody(message.body, it, copyable) }
          ?: body(message.body, message.contentType),
    )

  private fun decodedBody(body: ApiBody?, text: String, copyable: Boolean): ApiBodyContent? {
    val bytes = body?.bytes ?: return null
    val size = (body.size ?: bytes.size.toLong()).bytes
    return ApiBodyContent.Text(text, size, truncated = false, copyable = copyable)
  }

  fun body(body: ApiBody?, contentType: String?): ApiBodyContent {
    if (body == null || body.size == 0L) return Empty
    val bytes = body.bytes
    if (bytes == null) return ApiBodyContent.NotStored(body.size?.bytes)
    if (bytes.size == 0) return Empty
    val size = (body.size ?: bytes.size.toLong()).bytes
    if (!contentType.isText()) return ApiBodyContent.Binary(size)
    return ApiBodyContent.Text(pretty(bytes.utf8(), contentType), size, body.truncated)
  }

  // Leaves text as it is when it isn't JSON, or is cut short and so doesn't parse
  fun pretty(text: String, contentType: String?): String {
    if (!contentType.isJson()) return text
    return try {
      PrettyJson.encodeToString(JsonElement.serializer(), Json.parseToJsonElement(text))
    } catch (_: SerializationException) {
      text
    }
  }

  fun curl(call: ApiCall): String = buildString {
    val body = call.request.body
    val truncated = body?.truncated == true
    val bytes = body?.bytes?.takeIf { it.size > 0 && call.request.contentType.isText() }
    // A cut-short body would send a partial payload, so leave it out and say so
    if (bytes != null && truncated) appendLine("# Request body was truncated, so it's left out")
    append("curl")
    if (call.method != "GET") append(" -X ").append(call.method)
    append(' ').append(call.url.shellQuoted())
    for (header in call.request.headers.filterNot { it.name.lowercase() in CurlSetHeaders }) {
      append(" \\\n  -H ").append("${header.name}: ${header.value}".shellQuoted())
    }
    if (bytes != null && !truncated) {
      append(" \\\n  --data-raw ").append(bytes.utf8().shellQuoted())
    }
  }

  fun text(call: ApiCall, request: ApiMessageDetails, response: ApiMessageDetails?): String =
    buildString {
      appendLine("${call.method} ${call.url}")
      appendLine("Client: ${call.client}")
      appendLine("Started: ${call.startedAt}")
      appendLine("Duration: ${call.duration.inWholeMilliseconds} ms")
      appendLine("Outcome: ${call.outcome}")
      call.statusCode?.let { appendLine("Status: $it") }
      call.error?.let { appendLine("Error: ${it.type}: ${it.message.orEmpty()}") }
      appendLine()
      appendLine("--- Request ---")
      appendMessage(request)
      if (response != null) {
        appendLine()
        appendLine("--- Response ---")
        appendMessage(response)
      }
    }

  private fun StringBuilder.appendMessage(message: ApiMessageDetails) {
    for (header in message.headers) appendLine("${header.name}: ${header.value}")
    when (val body = message.body) {
      Empty -> Unit
      is Text -> {
        appendLine()
        appendLine(body.text)
        if (body.truncated) appendLine("[truncated, ${body.size} in total]")
      }
      is Binary -> {
        appendLine()
        appendLine("[binary body, ${body.size}]")
      }
      is NotStored -> {
        appendLine()
        appendLine("[body not stored, ${body.size ?: "unknown size"}]")
      }
    }
  }

  private fun String.shellQuoted(): String = "'" + replace("'", "'\\''") + "'"

  private fun String?.mediaType(): String? = this?.substringBefore(';')?.trim()?.lowercase()

  private fun String?.isJson(): Boolean {
    val type = mediaType() ?: return false
    return type == "application/json" || type.endsWith("+json")
  }

  private fun String?.isText(): Boolean {
    val type = mediaType() ?: return false
    return type.startsWith("text/") ||
      isJson() ||
      type == "application/x-www-form-urlencoded" ||
      type == "application/xml" ||
      type == "application/javascript" ||
      type.endsWith("+xml")
  }
}

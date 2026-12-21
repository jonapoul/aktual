package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiCall
import aktual.apilog.ApiHeader
import aktual.apilog.ApiMessage
import aktual.apilog.RecordedApiCall
import aktual.apilog.isSyncPath
import aktual.apilog.vm.ApiCallFormatter.isText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Recorded calls as a HAR 1.2 file, which browser dev tools and HAR viewers open. Sync bodies hold
 * budget data, so they're left out like in the other exports.
 */
internal object ApiCallHar {
  private const val HTTP_VERSION = "HTTP/1.1"
  private val json = Json { prettyPrint = true }

  fun encode(calls: List<RecordedApiCall>, version: String): String =
    json.encodeToString(
      JsonObject.serializer(),
      buildJsonObject {
        putJsonObject("log") {
          put("version", "1.2")
          putJsonObject("creator") {
            put("name", "Aktual")
            put("version", version)
          }
          putJsonArray("entries") { calls.forEach { add(entry(it.call)) } }
        }
      },
    )

  private fun entry(call: ApiCall): JsonObject = buildJsonObject {
    val time = call.duration.inWholeMilliseconds
    val sync = isSyncPath(call.endpoint)
    put("startedDateTime", call.startedAt.toString())
    put("time", time)
    putJsonObject("request") {
      put("method", call.method)
      put("url", call.url)
      put("httpVersion", HTTP_VERSION)
      put("cookies", JsonArray(emptyList()))
      put("headers", headers(call.request.headers))
      put("queryString", queryString(call.url))
      call.request.body?.let { body ->
        postData(call.request, body, sync)?.let { put("postData", it) }
      }
      put("headersSize", -1)
      put("bodySize", call.request.body?.size ?: 0)
    }
    putJsonObject("response") { response(call, sync) }
    putJsonObject("cache") {}
    putJsonObject("timings") {
      put("send", 0)
      put("wait", time)
      put("receive", 0)
    }
    put("comment", comment(call, sync))
  }

  private fun JsonObjectBuilder.response(call: ApiCall, sync: Boolean) {
    val response = call.response
    put("status", call.statusCode ?: 0)
    put("statusText", "")
    put("httpVersion", HTTP_VERSION)
    put("cookies", JsonArray(emptyList()))
    put("headers", headers(response?.headers.orEmpty()))
    putJsonObject("content") {
      put("size", response?.body?.size ?: 0)
      put("mimeType", response?.contentType.orEmpty())
      response?.body?.let { body -> content(response, body, sync) }
    }
    put("redirectURL", "")
    put("headersSize", -1)
    put("bodySize", response?.body?.size ?: -1)
    call.error?.let { put("_error", "${it.type}: ${it.message.orEmpty()}") }
  }

  private fun postData(message: ApiMessage, body: ApiBody, sync: Boolean): JsonObject? {
    val bytes = body.bytes?.takeIf { !sync && message.contentType.isText() } ?: return null
    return buildJsonObject {
      put("mimeType", message.contentType.orEmpty())
      put("text", bytes.utf8())
    }
  }

  // Text as is, other kept bodies as base64, which HAR allows in a response but not a request
  private fun JsonObjectBuilder.content(message: ApiMessage, body: ApiBody, sync: Boolean) {
    val bytes = body.bytes?.takeIf { !sync } ?: return
    if (message.contentType.isText()) {
      put("text", bytes.utf8())
    } else {
      put("text", bytes.base64())
      put("encoding", "base64")
    }
  }

  private fun comment(call: ApiCall, sync: Boolean): String {
    val notes = buildList {
      add("Client: ${call.client}")
      if (sync) add("Sync bodies left out, as they hold budget data")
      if (call.request.body?.truncated == true) add("Request body truncated")
      if (call.response?.body?.truncated == true) add("Response body truncated")
    }
    return notes.joinToString(". ")
  }

  private fun headers(headers: List<ApiHeader>): JsonArray = buildJsonArray {
    headers.forEach { header ->
      addJsonObject {
        put("name", header.name)
        put("value", header.value)
      }
    }
  }

  // Left encoded, as HAR viewers show it
  private fun queryString(url: String): JsonArray = buildJsonArray {
    val query = url.substringAfter('?', "").substringBefore('#')
    query
      .split('&')
      .filter { it.isNotEmpty() }
      .forEach { pair ->
        addJsonObject {
          put("name", pair.substringBefore('='))
          put("value", pair.substringAfter('=', ""))
        }
      }
  }
}

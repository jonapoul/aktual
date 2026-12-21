package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiCall
import aktual.apilog.ApiCallError
import aktual.apilog.ApiCallId
import aktual.apilog.ApiHeader
import aktual.apilog.ApiMessage
import aktual.apilog.RecordedApiCall
import aktual.test.isEqualToList
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Buffer
import okio.ByteString.Companion.toByteString

class ApiCallHarTest {
  @Test
  fun `Encodes a call as a HAR entry`() = runTest {
    val har = encode(apiCall(url = "https://example.com/account/login?a=1&b=two#frag"))
    val log = har["log"]!!.jsonObject
    assertThat(log.string("version")).isEqualTo("1.2")
    assertThat(log["creator"]!!.jsonObject.string("version")).isEqualTo("1.2.3")

    val entry = log["entries"]!!.jsonArray.single().jsonObject
    assertThat(entry.string("startedDateTime")).isEqualTo("2026-12-20T12:00:00Z")
    assertThat(entry["time"]!!.jsonPrimitive.int).isEqualTo(120)

    val request = entry["request"]!!.jsonObject
    assertThat(request.string("method")).isEqualTo("POST")
    assertThat(request["queryString"].toString())
      .isEqualTo("""[{"name":"a","value":"1"},{"name":"b","value":"two"}]""")
    assertThat(request["headers"].toString())
      .isEqualTo("""[{"name":"Content-Type","value":"application/json"}]""")
    assertThat(request["postData"]!!.jsonObject.string("text"))
      .isEqualTo("""{"loginMethod":"password"}""")

    val response = entry["response"]!!.jsonObject
    assertThat(response["status"]!!.jsonPrimitive.int).isEqualTo(200)
    val content = response["content"]!!.jsonObject
    assertThat(content.string("mimeType")).isEqualTo("application/json; charset=utf-8")
    assertThat(content.string("text")).isEqualTo("""{"status":"ok"}""")
    assertThat(entry.string("comment")).isEqualTo("Client: Actual")
  }

  @Test
  fun `Binary responses are base64 and failures keep their error`() = runTest {
    val binary =
      ApiMessage(
        headers = emptyList(),
        contentType = "application/octet-stream",
        body = ApiBody(byteArrayOf(1, 2, 3).toByteString(), size = 3, truncated = false),
      )
    val entry =
      entry(
        apiCall(
          response = binary,
          outcome = HttpError,
          statusCode = 500,
          error = ApiCallError("ServerError", "boom"),
        ),
      )
    val response = entry["response"]!!.jsonObject
    val content = response["content"]!!.jsonObject
    assertThat(content.string("text")).isEqualTo("AQID")
    assertThat(content.string("encoding")).isEqualTo("base64")
    assertThat(response.string("_error")).isEqualTo("ServerError: boom")
  }

  @Test
  fun `Sync bodies are left out`() = runTest {
    val proto =
      ApiMessage(
        headers = listOf(ApiHeader("Content-Type", "application/actual-sync")),
        contentType = "application/actual-sync",
        body = ApiBody(byteArrayOf(9, 9, 9).toByteString(), size = 3, truncated = false),
      )
    val entry =
      entry(apiCall(url = "https://example.com/sync/sync", request = proto, response = proto))
    assertThat(entry["request"]!!.jsonObject.containsKey("postData")).isFalse()
    assertThat(entry["response"]!!.jsonObject["content"]!!.jsonObject.containsKey("text")).isFalse()
    assertThat(entry.string("comment"))
      .isEqualTo(
        "Client: Actual. Sync bodies left out, as they hold budget data",
      )
    assertThat(entry.toString()).doesNotContain("CQkJ")
  }

  @Test
  fun `Truncated bodies are noted`() = runTest {
    val request =
      ApiMessage(
        headers = emptyList(),
        contentType = "text/plain",
        body = textBody("abc", size = 100_000, truncated = true),
      )
    val entry = entry(apiCall(request = request))
    assertThat(entry.string("comment")).isEqualTo("Client: Actual. Request body truncated")
    assertThat(entry["request"]!!.jsonObject["bodySize"]!!.jsonPrimitive.int).isEqualTo(100_000)
  }

  @Test
  fun `Writes every page of calls`() = runTest {
    val calls = (1L..5L).map { RecordedApiCall(ApiCallId(it), apiCall(url = "https://x.com/$it")) }
    val pages = mutableListOf<ApiCallId?>()
    val har = write { after ->
      pages += after
      val from = after?.value ?: 0
      calls.filter { it.id.value > from }.take(2)
    }

    val urls = har.entries().map { it["request"]!!.jsonObject.string("url") }
    assertThat(urls).isEqualTo((1..5).map { "https://x.com/$it" })
    assertThat(pages).isEqualToList(null, ApiCallId(2), ApiCallId(4), ApiCallId(5))
  }

  @Test
  fun `Writes an empty log`() = runTest {
    val har = write { emptyList() }
    assertThat(har.entries()).isEmpty()
  }

  private suspend fun write(page: suspend (ApiCallId?) -> List<RecordedApiCall>): JsonObject {
    val buffer = Buffer()
    ApiCallHar.write(buffer, "1.2.3", page)
    return Json.parseToJsonElement(buffer.readUtf8()).jsonObject
  }

  private suspend fun encode(call: ApiCall): JsonObject = write { after ->
    if (after == null) listOf(RecordedApiCall(ApiCallId(1), call)) else emptyList()
  }

  private fun JsonObject.entries(): List<JsonObject> =
    get("log")!!.jsonObject["entries"]!!.jsonArray.map { it.jsonObject }

  private suspend fun entry(call: ApiCall): JsonObject = encode(call).entries().single()

  private fun JsonObject.string(key: String): String = get(key)!!.jsonPrimitive.content
}

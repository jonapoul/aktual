package aktual.apilog

import aktual.apilog.ApiLogRedactor.REDACTED
import aktual.test.FakeApiCallRecorder
import aktual.test.TestClock
import aktual.test.isEqualToList
import assertk.all
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import assertk.assertions.single
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.headersOf
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import okio.IOException

class ApiCallLogPluginTest {
  private val recorder = FakeApiCallRecorder()

  @Test
  fun `Records a successful call`() = runTest {
    val client = client { respondJson("""{"status":"ok"}""") }

    val response =
      client.post("https://server.com/sync/list-user-files?x=1") {
        header("Accept", "application/json")
        contentType(ContentType.Application.Json)
        setBody("""{"fileId":"abc"}""")
      }

    assertThat(response.bodyAsText()).isEqualTo("""{"status":"ok"}""")
    assertThat(recorder.calls).single().all {
      prop(ApiCall::client).isEqualTo(Actual)
      prop(ApiCall::method).isEqualTo("POST")
      prop(ApiCall::url).isEqualTo("https://server.com/sync/list-user-files?x=1")
      prop(ApiCall::endpoint).isEqualTo("/sync/list-user-files")
      prop(ApiCall::startedAt).isEqualTo(START)
      prop(ApiCall::duration).isEqualTo(150.milliseconds)
      prop(ApiCall::outcome).isEqualTo(Success)
      prop(ApiCall::statusCode).isEqualTo(200)
      prop(ApiCall::error).isNull()
      prop(ApiCall::request).all {
        prop(ApiMessage::headers).contains(ApiHeader("Accept", "application/json"))
        prop(ApiMessage::contentType).isEqualTo("application/json")
        prop(ApiMessage::body).isEqualTo(textBody("""{"fileId":"abc"}"""))
      }
      prop(ApiCall::response).isNotNull().all {
        prop(ApiMessage::headers).contains(ApiHeader("Content-Type", "application/json"))
        prop(ApiMessage::body).isEqualTo(textBody("""{"status":"ok"}"""))
      }
    }
  }

  @Test
  fun `Records nothing while disabled`() = runTest {
    recorder.enabled = false
    val client = client { respondJson("{}") }

    client.get("https://server.com/info")

    assertThat(recorder.calls).isEmpty()
  }

  @Test
  fun `Records error responses before they're thrown`() = runTest {
    val client = client {
      respond(
        content = """{"reason":"not-found"}""",
        status = NotFound,
        headers = headersOf(HttpHeaders.ContentType, "application/json"),
      )
    }

    assertFailure { client.get("https://server.com/sync/get-user-file-info") }
      .isInstanceOf<ClientRequestException>()

    assertThat(recorder.calls).single().all {
      prop(ApiCall::outcome).isEqualTo(HttpError)
      prop(ApiCall::statusCode).isEqualTo(404)
      prop(ApiCall::response)
        .isNotNull()
        .prop(ApiMessage::body)
        .isEqualTo(textBody("""{"reason":"not-found"}"""))
    }
  }

  @Test
  fun `Records network failures`() = runTest {
    val client = client { throw IOException("Connection reset") }

    assertFailure { client.get("https://server.com/info") }.isInstanceOf<IOException>()

    assertThat(recorder.calls).single().all {
      prop(ApiCall::outcome).isEqualTo(Failure)
      prop(ApiCall::statusCode).isNull()
      prop(ApiCall::response).isNull()
      prop(ApiCall::error)
        .isEqualTo(ApiCallError(IOException::class.qualifiedName!!, "Connection reset"))
    }
  }

  @Test
  fun `Doesn't record cancelled calls`() = runTest {
    val client = client { throw CancellationException("Left the screen") }

    assertFailure { client.get("https://server.com/info") }.isInstanceOf<CancellationException>()

    assertThat(recorder.calls).isEmpty()
  }

  @Test
  fun `Redacts secrets`() = runTest {
    val client = client { respondJson("""{"status":"ok","data":{"token":"abc123","id":1}}""") }

    client.post("https://server.com/secret?token=xyz&page=2") {
      header("X-ACTUAL-TOKEN", "abc123")
      contentType(ContentType.Application.Json)
      setBody("""{"name":"simplefin_token","value":"hunter2","password":"pw"}""")
    }

    val call = recorder.calls.single()
    assertThat(call.url).isEqualTo("https://server.com/secret?token=$REDACTED&page=2")
    assertThat(call.request.headers).contains(ApiHeader("X-ACTUAL-TOKEN", REDACTED))
    assertThat(call.request.body?.bytes?.utf8())
      .isEqualTo("""{"name":"simplefin_token","value":"$REDACTED","password":"$REDACTED"}""")
    assertThat(call.response?.body?.bytes?.utf8())
      .isEqualTo("""{"status":"ok","data":{"token":"$REDACTED","id":1}}""")
  }

  @Test
  fun `Redacts secrets in form bodies`() = runTest {
    val client = client { respondJson("{}") }

    client.post("https://server.com/account/login") {
      contentType(ContentType.Application.FormUrlEncoded)
      setBody("loginMethod=password&password=hunter2")
    }

    assertThat(recorder.calls.single().request.body?.bytes?.utf8())
      .isEqualTo("loginMethod=password&password=$REDACTED")
  }

  @Test
  fun `Value is only redacted for the secrets endpoint`() = runTest {
    val client = client { respondJson("""{"value":"encrypted"}""") }

    client.get("https://server.com/sync/user-get-key")

    assertThat(recorder.calls.single().response?.body?.bytes?.utf8())
      .isEqualTo("""{"value":"encrypted"}""")
  }

  @Test
  fun `Truncates long text bodies`() = runTest {
    val text = "a".repeat(ApiLogLimits.MAX_BODY_BYTES.toInt() + 10)
    val client = client {
      respond(text, headers = headersOf(HttpHeaders.ContentType, "text/plain"))
    }

    assertThat(client.get("https://server.com/info").bodyAsText()).isEqualTo(text)

    assertThat(recorder.calls.single().response?.body).isNotNull().all {
      prop(ApiBody::truncated).isTrue()
      prop(ApiBody::size).isEqualTo(text.length.toLong())
      prop(ApiBody::bytes)
        .isNotNull()
        .prop(ByteString::size)
        .isEqualTo(ApiLogLimits.MAX_BODY_BYTES.toInt())
    }
  }

  @Test
  fun `Stores only the size of binary bodies`() = runTest {
    val bytes = ByteArray(100) { it.toByte() }
    val client = client {
      respond(bytes, headers = headersOf(HttpHeaders.ContentType, "application/octet-stream"))
    }

    client.post("https://server.com/sync/upload-user-file") {
      contentType(ContentType.Application.OctetStream)
      setBody(bytes)
    }

    val call = recorder.calls.single()
    assertThat(call.request.body).isEqualTo(ApiBody(bytes = null, size = 100, truncated = false))
    assertThat(call.response?.body).isNotNull().all {
      prop(ApiBody::bytes).isNull()
      prop(ApiBody::truncated).isFalse()
    }
  }

  @Test
  fun `Stores sync bodies when sync data is switched on`() = runTest {
    recorder.syncData = true
    postSync()

    val call = recorder.calls.single()
    val expected = ApiBody(bytes = SyncBytes.toByteString(), size = 100, truncated = false)
    assertThat(call.request.body).isEqualTo(expected)
    assertThat(call.response?.body).isEqualTo(expected)
  }

  @Test
  fun `Stores only the size of sync bodies by default`() = runTest {
    postSync()

    val call = recorder.calls.single()
    val expected = ApiBody(bytes = null, size = 100, truncated = false)
    assertThat(call.request.body).isEqualTo(expected)
    assertThat(call.response?.body).isEqualTo(expected)
  }

  private suspend fun postSync() {
    val client = client {
      respond(SyncBytes, headers = headersOf(HttpHeaders.ContentType, "application/actual-sync"))
    }
    client.post("https://server.com/actual/sync/sync") {
      contentType(ContentType("application", "actual-sync"))
      setBody(SyncBytes)
    }
  }

  @Test
  fun `Normalises IDs in endpoints`() {
    assertThat(normaliseEndpoint("/repos/owner/repo/releases/12345"))
      .isEqualTo("/repos/owner/repo/releases/{id}")
    assertThat(normaliseEndpoint("/budget/3f2c8a40-1d2e-4b5f-9a6b-7c8d9e0f1a2b/files"))
      .isEqualTo("/budget/{id}/files")
    assertThat(normaliseEndpoint("/sync/download-user-file")).isEqualTo("/sync/download-user-file")
    assertThat(normaliseEndpoint("")).isEqualTo("/")
  }

  @Test
  fun `Records every client`() = runTest {
    val client = client(GitHub) { respondJson("{}") }

    client.get("https://api.github.com/repos/a/b")

    assertThat(recorder.calls.map { it.client }).isEqualToList(GitHub)
  }

  private fun client(
    apiClient: ApiClient = Actual,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
  ) =
    HttpClient(MockEngine(handler)) {
      expectSuccess = true
      install(apiCallLogPlugin(apiClient, recorder, TestClock(START, START + 150.milliseconds)))
    }

  private fun MockRequestHandleScope.respondJson(json: String) =
    respond(json, headers = headersOf(HttpHeaders.ContentType, "application/json"))

  private fun textBody(text: String) =
    ApiBody(
      bytes = text.encodeUtf8(),
      size = text.encodeToByteArray().size.toLong(),
      truncated = false,
    )

  private companion object {
    val START: Instant = Instant.parse("2026-12-20T12:00:00Z")
  }
}

private val SyncBytes = ByteArray(100) { it.toByte() }

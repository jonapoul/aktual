package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiHeader
import aktual.apilog.ApiMessage
import aktual.core.model.bytes
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import kotlin.test.Test
import okio.ByteString.Companion.encodeUtf8

class ApiCallFormatterTest {
  @Test
  fun `Pretty prints JSON`() {
    val body = ApiCallFormatter.body(textBody("""{"a":1,"b":[true]}"""), "application/json")
    assertThat(body)
      .isEqualTo(
        ApiBodyContent.Text(
          text =
            """
            {
              "a": 1,
              "b": [
                true
              ]
            }
            """
              .trimIndent(),
          size = 18.bytes,
          truncated = false,
        ),
      )
  }

  @Test
  fun `Leaves truncated JSON as it is`() {
    val body =
      ApiCallFormatter.body(
        textBody("""{"a":1,"b""", size = 1000, truncated = true),
        "application/json",
      )
    assertThat(body)
      .isEqualTo(ApiBodyContent.Text(text = """{"a":1,"b""", size = 1000.bytes, truncated = true))
  }

  @Test
  fun `Leaves plain text as it is`() {
    val body = ApiCallFormatter.body(textBody("""{"a":1}"""), "text/plain")
    assertThat(body).isEqualTo(ApiBodyContent.Text("""{"a":1}""", 7.bytes, truncated = false))
  }

  @Test
  fun `Body kinds`() {
    assertThat(ApiCallFormatter.body(null, null)).isEqualTo(Empty)
    assertThat(ApiCallFormatter.body(ApiBody(bytes = null, size = 0, truncated = false), null))
      .isEqualTo(Empty)
    assertThat(ApiCallFormatter.body(ApiBody(bytes = null, size = 500, truncated = false), null))
      .isEqualTo(ApiBodyContent.NotStored(500.bytes))
    assertThat(
        ApiCallFormatter.body(
          ApiBody(bytes = "abc".encodeUtf8(), size = null, truncated = false),
          "application/octet-stream",
        ),
      )
      .isEqualTo(ApiBodyContent.Binary(3.bytes))
  }

  @Test
  fun `cURL command quotes the URL, headers and body`() {
    val call =
      apiCall(
        request =
          ApiMessage(
            headers = listOf(ApiHeader("X-Actual-Token", "<redacted>")),
            contentType = "application/json",
            body = textBody("""{"name":"it's"}"""),
          ),
      )
    assertThat(ApiCallFormatter.curl(call))
      .isEqualTo(
        """
        curl -X POST 'https://example.com/account/login' \
          -H 'X-Actual-Token: <redacted>' \
          --data-raw '{"name":"it'\''s"}'
        """
          .trimIndent(),
      )
  }

  @Test
  fun `cURL command skips -X for GET and binary bodies`() {
    val call =
      apiCall(
        method = "GET",
        request =
          ApiMessage(
            headers = emptyList(),
            contentType = "application/octet-stream",
            body = ApiBody(bytes = "abc".encodeUtf8(), size = 3, truncated = false),
          ),
      )
    assertThat(ApiCallFormatter.curl(call)).isEqualTo("curl 'https://example.com/account/login'")
  }

  @Test
  fun `cURL command leaves out truncated bodies and headers curl sets`() {
    val call =
      apiCall(
        request =
          ApiMessage(
            headers =
              listOf(ApiHeader("Content-Length", "100000"), ApiHeader("Host", "example.com")),
            contentType = "application/json",
            body = textBody("""{"a":""", size = 100_000, truncated = true),
          ),
      )
    assertThat(ApiCallFormatter.curl(call))
      .isEqualTo(
        """
        # Request body was truncated, so it's left out
        curl -X POST 'https://example.com/account/login'
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Text export holds both messages`() {
    val call = apiCall()
    val text =
      ApiCallFormatter.text(
        call,
        ApiCallFormatter.message(call.request),
        call.response?.let(ApiCallFormatter::message),
      )
    assertThat(text).contains("POST https://example.com/account/login")
    assertThat(text).contains("Status: 200")
    assertThat(text).contains("--- Request ---")
    assertThat(text).contains(""""loginMethod": "password"""")
    assertThat(text).contains("--- Response ---")
    assertThat(text).contains(""""status": "ok"""")
  }
}

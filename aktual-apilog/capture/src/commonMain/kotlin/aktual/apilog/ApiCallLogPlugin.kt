package aktual.apilog

import aktual.apilog.ApiLogLimits.MAX_BODY_BYTES
import aktual.core.utils.runSuspendCatching
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.isSaved
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentLength
import io.ktor.http.contentType
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant
import okio.ByteString.Companion.toByteString

/**
 * Records every HTTP call made by the client into [recorder], while it's enabled. Runs inside the
 * default response validation, so it sees error responses before they're thrown.
 */
fun apiCallLogPlugin(client: ApiClient, recorder: ApiCallRecorder, clock: Clock) =
  createClientPlugin("ApiCallLog") {
    val capture = ApiCallCapture(client, recorder, clock)

    on(Send) { request ->
      if (!recorder.isEnabled()) return@on proceed(request)

      val startedAt = clock.now()
      val keepSync = recorder.recordsSyncData()
      try {
        proceed(request).also { call ->
          capture.response(request, startedAt, call.response, keepSync)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: ResponseException) {
        capture.response(request, startedAt, e.response, keepSync)
        throw e
      } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        capture.failure(request, startedAt, e, keepSync)
        throw e
      }
    }
  }

private class ApiCallCapture(
  private val client: ApiClient,
  private val recorder: ApiCallRecorder,
  private val clock: Clock,
) {
  suspend fun response(
    request: HttpRequestBuilder,
    startedAt: Instant,
    response: HttpResponse,
    keepSync: Boolean,
  ) {
    // Logging must never break the request it's logging
    runSuspendCatching {
      val status = response.status
      recorder.record(
        call(request, startedAt, keepSync)
          .copy(
            outcome = if (status.isError()) HttpError else Success,
            statusCode = status.value,
            response = message(response, request.url.build().encodedPath, keepSync),
          ),
      )
    }
  }

  fun failure(
    request: HttpRequestBuilder,
    startedAt: Instant,
    error: Exception,
    keepSync: Boolean,
  ) {
    runCatching {
      recorder.record(
        call(request, startedAt, keepSync)
          .copy(error = ApiCallError(error::class.qualifiedName ?: "Unknown", error.message)),
      )
    }
  }

  private fun call(request: HttpRequestBuilder, startedAt: Instant, keepSync: Boolean): ApiCall {
    val url = request.url.build()
    return ApiCall(
      client = client,
      method = request.method.value,
      url = ApiLogRedactor.url(url),
      endpoint = normaliseEndpoint(url.encodedPath),
      startedAt = startedAt,
      duration = clock.now() - startedAt,
      outcome = Failure,
      statusCode = null,
      error = null,
      request = request.toMessage(url.encodedPath, keepSync),
      response = null,
    )
  }

  private fun HttpRequestBuilder.toMessage(path: String, keepSync: Boolean): ApiMessage {
    val content = body as? OutgoingContent
    val contentType = content?.contentType
    val contentHeaders =
      listOfNotNull(
        contentType?.let { ApiHeader("Content-Type", it.toString()) },
        content?.contentLength?.let { ApiHeader("Content-Length", it.toString()) },
      )
    return ApiMessage(
      headers = ApiLogRedactor.headers(headers.build().toApiHeaders() + contentHeaders),
      contentType = contentType?.toString(),
      body = content?.toBody(contentType, path, keepSync),
    )
  }

  private fun OutgoingContent.toBody(
    contentType: ContentType?,
    path: String,
    keepSync: Boolean,
  ): ApiBody? =
    when (this) {
      is ContentWrapper -> delegate().toBody(contentType, path, keepSync)
      is NoContent,
      is ProtocolUpgrade -> null
      is ByteArrayContent -> body(bytes(), contentType, path, keepSync)
      // Streamed: reading it here would consume it before it's sent
      is ReadChannelContent,
      is WriteChannelContent -> ApiBody(bytes = null, size = contentLength, truncated = false)
    }

  private suspend fun message(response: HttpResponse, path: String, keepSync: Boolean): ApiMessage {
    val contentType = response.contentType()
    val body =
      if (response.isSaved) {
        body(response.readRawBytes(), contentType, path, keepSync)
      } else {
        response.contentLength()?.let { ApiBody(bytes = null, size = it, truncated = false) }
      }
    return ApiMessage(
      headers = ApiLogRedactor.headers(response.headers.toApiHeaders()),
      contentType = contentType?.toString(),
      body = body,
    )
  }

  private fun body(
    bytes: ByteArray,
    contentType: ContentType?,
    path: String,
    keepSync: Boolean,
  ): ApiBody? {
    if (bytes.isEmpty()) return null
    if (!contentType.isText()) {
      // Sync bodies are protobuf holding budget data, kept only when that's switched on
      return if (keepSync && isSyncPath(path)) {
        capped(bytes, bytes.size.toLong())
      } else {
        ApiBody(bytes = null, size = bytes.size.toLong(), truncated = false)
      }
    }
    val text = bytes.decodeToString()
    val redacted =
      when {
        contentType.isJson() -> ApiLogRedactor.json(text, path)
        contentType.isForm() -> ApiLogRedactor.form(text, path)
        else -> text
      }
    return capped(redacted.encodeToByteArray(), bytes.size.toLong())
  }

  private fun capped(stored: ByteArray, size: Long) =
    ApiBody(
      bytes = stored.copyOf(minOf(stored.size, MAX_BODY_BYTES.toInt())).toByteString(),
      size = size,
      truncated = stored.size > MAX_BODY_BYTES,
    )

  private fun Headers.toApiHeaders(): List<ApiHeader> =
    entries().flatMap { (name, values) -> values.map { ApiHeader(name, it) } }

  private fun HttpStatusCode.isError() = value >= ERROR_STATUS

  private fun ContentType?.isJson(): Boolean =
    this != null && (match(ContentType.Application.Json) || contentSubtype.endsWith("+json"))

  private fun ContentType?.isForm(): Boolean =
    this != null && match(ContentType.Application.FormUrlEncoded)

  private fun ContentType?.isText(): Boolean =
    this != null &&
      (match(ContentType.Text.Any) ||
        isJson() ||
        match(ContentType.Application.Xml) ||
        contentSubtype.endsWith("+xml") ||
        isForm() ||
        match(ContentType.Application.JavaScript))

  private companion object {
    const val ERROR_STATUS = 400
  }
}

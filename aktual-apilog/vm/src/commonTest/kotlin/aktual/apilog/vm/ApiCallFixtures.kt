package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiCall
import aktual.apilog.ApiCallError
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiHeader
import aktual.apilog.ApiMessage
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import okio.ByteString.Companion.encodeUtf8

internal fun textBody(text: String, size: Long? = null, truncated: Boolean = false) =
  ApiBody(bytes = text.encodeUtf8(), size = size ?: text.length.toLong(), truncated = truncated)

internal fun apiCall(
  method: String = "POST",
  url: String = "https://example.com/account/login",
  request: ApiMessage =
    ApiMessage(
      headers = listOf(ApiHeader("Content-Type", "application/json")),
      contentType = "application/json",
      body = textBody("""{"loginMethod":"password"}"""),
    ),
  response: ApiMessage? =
    ApiMessage(
      headers = listOf(ApiHeader("Content-Type", "application/json")),
      contentType = "application/json; charset=utf-8",
      body = textBody("""{"status":"ok"}"""),
    ),
  outcome: ApiCallOutcome = Success,
  statusCode: Int? = 200,
  error: ApiCallError? = null,
) =
  ApiCall(
    client = Actual,
    method = method,
    url = url,
    endpoint = url.substringAfter("example.com"),
    startedAt = Instant.parse("2026-12-20T12:00:00Z"),
    duration = 120.milliseconds,
    outcome = outcome,
    statusCode = statusCode,
    error = error,
    request = request,
    response = response,
  )

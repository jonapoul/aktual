package aktual.api

import aktual.api.client.AktualHeaders
import aktual.apilog.ApiCallRecorder
import aktual.apilog.ApiClient
import aktual.apilog.apiCallLogPlugin
import aktual.log
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlin.time.Clock
import kotlinx.serialization.json.Json

fun buildKtorClient(
  json: Json,
  client: ApiClient,
  engine: HttpClientEngine,
  recorder: ApiCallRecorder,
  clock: Clock,
  isDebug: Boolean = false,
  extraConfig: HttpClientConfig<*>.() -> Unit = {},
): HttpClient =
  HttpClient(engine) {
    // Throws ResponseExceptions for non-2xx responses
    expectSuccess = true

    // First, so it sees failures from every plugin installed after it
    install(apiCallLogPlugin(client, recorder, clock))

    install(ContentNegotiation) { json(json) }

    // No timeouts by default, only for requests that set their own
    install(HttpTimeout)

    if (isDebug) {
      install(Logging) {
        logger = AktualKtorLogger(client.name.uppercase())
        level = HEADERS
        format = OkHttp
        sanitizeHeader { it == AktualHeaders.TOKEN || it == AktualHeaders.PASSWORD }
      }
    }

    extraConfig()
  }

private class AktualKtorLogger(private val tag: String) : Logger {
  override fun log(message: String) = log.v(tag) { message }
}

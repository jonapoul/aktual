package aktual.test

import aktual.api.buildKtorClient
import aktual.apilog.ApiCallRecorder
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import kotlin.time.Clock
import kotlinx.serialization.json.Json

fun testHttpClient(
  engine: HttpClientEngine,
  json: Json = PrettyJson,
  recorder: ApiCallRecorder = Disabled,
): HttpClient =
  buildKtorClient(
    json = json,
    client = Actual,
    engine = engine,
    recorder = recorder,
    clock = Clock.System,
  )

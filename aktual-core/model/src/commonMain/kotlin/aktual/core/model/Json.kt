package aktual.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

companion val JsonObject.Empty: JsonObject
  get() = JsonObject(emptyMap())

val AktualJson = Json {
  encodeDefaults = true
  ignoreUnknownKeys = true
  explicitNulls = false
}

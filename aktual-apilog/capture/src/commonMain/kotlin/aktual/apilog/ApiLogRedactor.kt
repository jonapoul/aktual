package aktual.apilog

import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.formUrlEncode
import io.ktor.http.parseQueryString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Strips secrets before anything is written to disk
internal object ApiLogRedactor {
  const val REDACTED = "REDACTED"

  private val SensitiveHeaders =
    setOf("x-actual-token", "x-actual-password", "authorization", "cookie", "set-cookie")

  private val SensitiveFields = setOf("password", "currentpassword", "token", "key", "secret")

  // The secrets endpoint sends the secret itself as "value"
  private val SensitiveFieldsByPath = mapOf("/secret" to setOf("value"))

  private val json = Json

  fun headers(headers: List<ApiHeader>): List<ApiHeader> = headers.map {
    if (it.name.lowercase() in SensitiveHeaders) it.copy(value = REDACTED) else it
  }

  fun url(url: Url): String {
    val sensitive = url.parameters.names().filter { it.lowercase() in SensitiveFields }
    if (sensitive.isEmpty()) return url.toString()
    return URLBuilder(url).apply { sensitive.forEach { parameters[it] = REDACTED } }.buildString()
  }

  // Returns the text unchanged if it isn't valid JSON
  fun json(text: String, path: String): String {
    val element = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return text
    return element.redact(fields(path)).toString()
  }

  fun form(text: String, path: String): String {
    val fields = fields(path)
    val params = parseQueryString(text)
    if (params.names().none { it.lowercase() in fields }) return text
    return Parameters.build {
        params.forEach { name, values ->
          appendAll(name, if (name.lowercase() in fields) values.map { REDACTED } else values)
        }
      }
      .formUrlEncode()
  }

  private fun fields(path: String) = SensitiveFields + SensitiveFieldsByPath[path].orEmpty()

  private fun JsonElement.redact(fields: Set<String>): JsonElement =
    when (this) {
      is JsonObject ->
        JsonObject(
          mapValues { (name, value) ->
            if (name.lowercase() in fields && value is JsonPrimitive && value != JsonNull) {
              JsonPrimitive(REDACTED)
            } else {
              value.redact(fields)
            }
          },
        )
      is JsonArray -> JsonArray(map { it.redact(fields) })
      is JsonPrimitive -> this
    }
}

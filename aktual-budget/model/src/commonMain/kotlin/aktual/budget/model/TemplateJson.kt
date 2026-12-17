package aktual.budget.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Reads and writes a category's goal_def as upstream stores it. Anything we don't fully understand
 * becomes [Template.Unknown], rather than being misread or stopping the category from loading.
 */
object TemplateJson {
  private const val DIRECTIVE = "directive"
  private const val PRIORITY = "priority"
  private const val STARTING = "starting"

  private val json = Json {
    encodeDefaults = true
    explicitNulls = false
  }

  fun decode(string: String): List<Template> =
    when (val element = json.parseToJsonElement(string)) {
      is JsonArray -> element.map(::decode)
      JsonNull -> emptyList()
      is JsonObject,
      is JsonPrimitive -> listOf(Template.Unknown(element))
    }

  fun encode(templates: List<Template>): String = JsonArray(templates.map(::encode)).toString()

  private fun decode(element: JsonElement): Template =
    try {
      json.decodeFromJsonElement(Template.serializer(), element.jsonObject.normalised())
    } catch (_: IllegalArgumentException) {
      Template.Unknown(element)
    }

  // The directive follows from the type. Upstream writes unset values as null, or an empty string
  // for the start date
  private fun JsonObject.normalised(): JsonObject =
    JsonObject(
      filterNot { [key, value] ->
        key == DIRECTIVE || key == STARTING && (value as? JsonPrimitive)?.contentOrNull == ""
      }
        .mapNotNull { [key, value] -> value.withoutNulls()?.let { key to it } }
        .toMap(),
    )

  private fun JsonElement.withoutNulls(): JsonElement? =
    when (this) {
      JsonNull -> null
      is JsonObject -> JsonObject(filterValues { it != JsonNull })
      is JsonArray,
      is JsonPrimitive -> this
    }

  // Upstream expects an explicit null when there's no priority
  private fun encode(template: Template): JsonElement =
    when (template) {
      is Unknown -> template.json
      is Invalid -> template.toJson(directive = "error")
      is LongTermGoal -> template.toJson(directive = "goal", PRIORITY to JsonNull)
      is Prioritised -> template.toJson(directive = "template")
      is Remainder,
      is Cap -> template.toJson(directive = "template", PRIORITY to JsonNull)
    }

  private fun Template.toJson(directive: String, vararg extras: Pair<String, JsonElement>) =
    JsonObject(
      json.encodeToJsonElement(Template.serializer(), this).jsonObject +
        extras +
        (DIRECTIVE to JsonPrimitive(directive)),
    )
}

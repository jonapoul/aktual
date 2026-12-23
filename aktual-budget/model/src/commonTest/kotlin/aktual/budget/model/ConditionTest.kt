package aktual.budget.model

import aktual.test.PrettyJson
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

class ConditionTest {
  @Test
  fun `Multiple conditions`() {
    val json =
      """
      [
        {
          "field": "account",
          "op": "is",
          "value": "eb08ea4f-bbb0-437f-873a-1fdee4154683",
          "type": "id"
        },
        {
          "field": "payee",
          "op": "is",
          "value": "92ac5221-2605-419d-821a-6ec04ea38b57",
          "type": "id"
        }
      ]
      """
        .trimIndent()

    val data =
      listOf(
        Condition(
          field = Account,
          operator = Is,
          type = Id,
          value = JsonPrimitive("eb08ea4f-bbb0-437f-873a-1fdee4154683"),
        ),
        Condition(
          field = Payee,
          operator = Is,
          type = Id,
          value = JsonPrimitive("92ac5221-2605-419d-821a-6ec04ea38b57"),
        ),
      )

    val serialized = PrettyJson.encodeToString(data)
    assertThat(serialized).isEqualTo(json)

    val deserialized =
      PrettyJson.decodeFromString(ListSerializer(Condition.serializer()), serialized)
    assertThat(deserialized).isEqualTo(data)
  }

  @Test
  fun `Single condition with array value`() {
    val json =
      """
      [
        {
          "field": "category",
          "op": "oneOf",
          "value": [
            "e9e1e6e6-6c1b-44c3-9392-8e435ae662f3",
            "711b4c36-86f5-4206-a815-01bfa83cc5b0",
            "69779c92-2c05-44d3-8b7d-1f4be08ac423",
            "8cf36dde-948f-49d5-9648-754df0000b72",
            "7e740971-7cfe-46bf-8ea4-0d428a65f7a3",
            "8114e829-af7c-4488-ad74-783bd91a9718",
            "9dfb243f-9ab8-4b7d-9411-a79f78f23125",
            "474c707c-fab7-490d-9b33-ea8912c6fe9b"
          ],
          "type": "id"
        }
      ]
      """
        .trimIndent()

    val data =
      listOf(
        Condition(
          field = Category,
          operator = OneOf,
          type = Id,
          value =
            JsonArray(
              content =
                listOf(
                    "e9e1e6e6-6c1b-44c3-9392-8e435ae662f3",
                    "711b4c36-86f5-4206-a815-01bfa83cc5b0",
                    "69779c92-2c05-44d3-8b7d-1f4be08ac423",
                    "8cf36dde-948f-49d5-9648-754df0000b72",
                    "7e740971-7cfe-46bf-8ea4-0d428a65f7a3",
                    "8114e829-af7c-4488-ad74-783bd91a9718",
                    "9dfb243f-9ab8-4b7d-9411-a79f78f23125",
                    "474c707c-fab7-490d-9b33-ea8912c6fe9b",
                  )
                  .map(::JsonPrimitive),
            ),
        ),
      )

    val serialized = PrettyJson.encodeToString(data)
    assertThat(serialized).isEqualTo(json)

    val deserialized =
      PrettyJson.decodeFromString(ListSerializer(Condition.serializer()), serialized)
    assertThat(deserialized).isEqualTo(data)
  }

  @Test
  fun `Has none of tags`() {
    val json = """{"field":"notes","op":"hasNoneOfTags","value":"#work","type":"string"}"""
    val condition = PrettyJson.decodeFromString(Condition.serializer(), json)
    assertThat(condition)
      .isEqualTo(
        Condition(
          field = Notes,
          operator = HasNoneOfTags,
          type = ConditionType.String,
          value = JsonPrimitive("#work"),
        ),
      )
    assertThat(condition.operator.string()).isEqualTo("hasNoneOfTags")
  }

  @Test
  fun `Unrecognised operators keep their name when saved again`() {
    val json =
      """[{"field":"notes","op":"hasFoo","value":"#a"},{"field":"notes","op":"is","value":"b"}]"""
    val serializer = ListSerializer(Condition.serializer())

    val conditions = PrettyJson.decodeFromString(serializer, json)

    assertThat(conditions.map { it.operator }).isEqualTo(listOf(Operator.Unknown("hasFoo"), Is))
    assertThat(conditions.map { it.hasUnknownOperator }).isEqualTo(listOf(true, false))
    val saved = PrettyJson.encodeToString(serializer, conditions)
    assertThat(PrettyJson.decodeFromString(serializer, saved)).isEqualTo(conditions)
  }

  @Test
  fun `Unrecognised enum values decode as Unknown`() {
    val json =
      """{"field":"new-field","op":"is","value":"abc","type":"new-type","conditionsOp":"xor"}"""

    val condition = PrettyJson.decodeFromString(Condition.serializer(), json)

    assertThat(condition)
      .isEqualTo(
        Condition(
          field = Unknown,
          operator = Is,
          type = Unknown,
          conditionsOp = Unknown,
          value = JsonPrimitive("abc"),
        ),
      )
  }
}

package aktual.budget.model

import aktual.budget.model.Template.Limit
import aktual.budget.model.Template.Period
import aktual.test.isEqualToList
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.single
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.Json

class TemplateJsonTest {
  @Test
  fun `Reads templates stored from notes`() {
    val json =
      """
      [
        {"type":"simple","monthly":10.5,"limit":{"amount":50,"hold":null,"period":"monthly","start":null},"priority":0,"directive":"template"},
        {"type":"by","amount":600,"month":"2025-11","annual":false,"from":null,"priority":2,"directive":"template"},
        {"type":"schedule","name":"Rent","priority":0,"directive":"template","full":null},
        {"type":"remainder","priority":null,"directive":"template","weight":1,"limit":null},
        {"type":"goal","amount":1234,"priority":null,"directive":"goal"}
      ]
      """
        .trimIndent()

    assertThat(TemplateJson.decode(json))
      .isEqualToList(
        Template.Simple(monthly = 10.5, limit = Limit(50.0, period = Monthly), priority = 0),
        Template.By(600.0, YearMonth(2025, 11), annual = false, priority = 2),
        Template.Schedule(name = "Rent", priority = 0),
        Template.Remainder(weight = 1.0),
        Template.LongTermGoal(amount = 1234.0),
      )
  }

  @Test
  fun `Reads a monthly automation without a start date`() {
    val json =
      """[{"type":"periodic","amount":50,"period":{"period":"month","amount":1},"starting":"","directive":"template","priority":1}]"""

    assertThat(TemplateJson.decode(json))
      .isEqualToList(Template.Periodic(50.0, Period(Month, 1), priority = 1))
  }

  @Test
  fun `Every type survives being written and read`() {
    val day = LocalDate(2026, 1, 5)
    val month = YearMonth(2026, 6)
    val limit = Limit(amount = 20.0, hold = true, period = Weekly, start = day)
    val templates =
      listOf(
        Template.Percentage(7.5, previous = true, category = "all income", priority = 1),
        Template.Periodic(10.0, Period(Week, 2), day, limit, priority = 0),
        Template.By(100.0, month, annual = true, repeat = 2, priority = 0),
        Template.Spend(100.0, month, from = month, annual = false, repeat = 3, priority = 0),
        Template.Simple(limit = limit, priority = 0, description = "A note"),
        Template.Schedule("Rent", ScheduleId("id"), full = true, -5.5, Percent, priority = 0),
        Template.Average(numMonths = 3, adjustment = 20.0, adjustmentType = Fixed, priority = 0),
        Template.WeeklyAverage(numWeeks = 4, weekday = FRIDAY, priority = 0),
        Template.Copy(lookBack = 2, priority = 0),
        Template.Remainder(weight = 2.0, limit = limit),
        Template.Refill(priority = 3),
        Template.Cap(amount = 150.0, period = Daily),
        Template.LongTermGoal(amount = -5.0),
        Template.Invalid(line = "#template x", error = "No"),
      )

    assertThat(TemplateJson.decode(TemplateJson.encode(templates))).isEqualTo(templates)
  }

  @Test
  fun `Writes whole numbers and missing priorities as upstream does`() {
    val json = TemplateJson.encode(listOf(Template.Remainder(weight = 2.0)))

    assertThat(json)
      .isEqualTo("""[{"type":"remainder","weight":2,"priority":null,"directive":"template"}]""")
  }

  @Test
  fun `Keeps templates it doesn't understand`() {
    val newType = """{"type":"new","directive":"template","nested":{"a":null}}"""
    val newField = """{"type":"refill","directive":"template","priority":1,"extra":true}"""
    val badValue = """{"type":"goal","directive":"goal","amount":"lots"}"""

    for (template in listOf(newType, newField, badValue, "5")) {
      val decoded = TemplateJson.decode("[$template]")
      assertThat(decoded).single().isInstanceOf<Template.Unknown>()
      assertThat(Json.parseToJsonElement(TemplateJson.encode(decoded)))
        .isEqualTo(Json.parseToJsonElement("[$template]"))
    }
  }

  @Test
  fun `Null has no templates`() {
    assertThat(TemplateJson.decode("null")).isEmpty()
  }
}

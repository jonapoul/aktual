package aktual.budget.budgeting.domain

import aktual.budget.model.Template
import aktual.budget.model.Template.Limit
import aktual.budget.model.Template.Period
import aktual.test.isEqualToList
import assertk.all
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

// packages/loot-core/src/server/budget/template-notes.test.ts
@Suppress("TooManyFunctions")
class TemplateNotesTest {
  private val day = LocalDate(2025, 1, 7)

  @Test
  fun `Simple amounts`() {
    assertParses("#template 10", Template.Simple(10.0, priority = 0))
    assertParses("#template10", Template.Simple(10.0, priority = 0))
    assertParses("#template -103.23", Template.Simple(-103.23, priority = 0))
    assertParses("#template \$ 10.5", Template.Simple(10.5, priority = 0))
    assertParses("#template -0", Template.Simple(0.0, priority = 0))
    assertParses("#template-2 123.45", Template.Simple(123.45, priority = 2))
  }

  @Test
  fun limits() {
    assertParses(
      "#template up to 50",
      Template.Simple(limit = Limit(50.0, period = Monthly), priority = 0),
    )
    assertParses(
      "#template 10 up to 25 per day hold",
      Template.Simple(10.0, Limit(25.0, hold = true, period = Daily), priority = 0),
    )
    assertParses(
      "#template up to 100 per week starting 2025-01-07",
      Template.Simple(limit = Limit(100.0, period = Weekly, start = day), priority = 0),
    )
  }

  @Test
  fun schedules() {
    assertParses("#template schedule Rent", Template.Schedule("Rent", priority = 0))
    assertParses(
      "#template schedule full My Mortgage",
      Template.Schedule("My Mortgage", full = true, priority = 0),
    )
    assertParses(
      "#template schedule Net [flix] [increase 10%]",
      Template.Schedule(
        name = "Net [flix]",
        adjustment = 10.0,
        adjustmentType = Percent,
        priority = 0,
      ),
    )
    assertParses(
      "#template schedule Food [decrease 5.5]",
      Template.Schedule("Food", adjustment = -5.5, adjustmentType = Fixed, priority = 0),
    )
  }

  @Test
  fun percentages() {
    assertParses(
      "#template 7.5% of all income",
      Template.Percentage(7.5, previous = false, category = "all income", priority = 0),
    )
    assertParses(
      "#template 75 % of previous Dining Out",
      Template.Percentage(75.0, previous = true, category = "Dining Out", priority = 0),
    )
  }

  @Test
  fun `Repeating amounts`() {
    assertParses(
      "#template -300 repeat every week starting 2025-01-07",
      Template.Periodic(-300.0, Period(Week, 1), day, priority = 0),
    )
    assertParses(
      "#template 200 repeat every 2 months starting 2025-01-07 up to 50",
      Template.Periodic(
        amount = 200.0,
        period = Period(Month, 2),
        starting = day,
        limit = Limit(50.0, period = Monthly),
        priority = 0,
      ),
    )
  }

  @Test
  fun targets() {
    val month = YearMonth(2025, 7)
    assertParses("#template 500 by 2025-07", Template.By(500.0, month, priority = 0))
    assertParses(
      "#template 600 by 2025-07 repeat every month",
      Template.By(600.0, month, annual = false, priority = 0),
    )
    assertParses(
      "#template 900 by 2025-07 repeat every 3 years",
      Template.By(900.0, month, annual = true, repeat = 3, priority = 0),
    )
    assertParses(
      "#template 1100 by 2025-07 spend from 2025-02 repeat every 2 months",
      Template.Spend(
        amount = 1100.0,
        month = month,
        from = YearMonth(2025, 2),
        annual = false,
        repeat = 2,
        priority = 0,
      ),
    )
  }

  @Test
  fun `Remainders, averages and copies`() {
    assertParses("#template remainder", Template.Remainder(1.0))
    assertParses(
      "#template remainder 3 up to 10",
      Template.Remainder(3.0, Limit(10.0, period = Monthly)),
    )
    assertParses("#template average 6 months", Template.Average(6, priority = 0))
    assertParses(
      "#template-2 average 4 weeks on Friday [increase 10%]",
      Template.WeeklyAverage(
        numWeeks = 4,
        weekday = FRIDAY,
        adjustment = 10.0,
        adjustmentType = Percent,
        priority = 2,
      ),
    )
    assertParses("#template copy from 3 months ago", Template.Copy(3, priority = 0))
  }

  @Test
  fun `Long-term goals`() {
    assertParses("#goal 1234", Template.LongTermGoal(1234.0))
  }

  @Test
  fun `Rejects what upstream can't read`() {
    val lines =
      listOf(
        "#template",
        "#template broken template",
        "#template-10",
        "#template 10.123",
        "#template 10 by 2025-12 and more",
        "#template -100 by 2026-12",
        "#template -100 by 2026-12 spend from 2026-10",
        "#template 100 repeat every 0 days starting 2026-09-01",
        "#template 100 repeat every 002 days starting 2026-09-01",
        "#template 100 repeat every month starting 2026-09-01",
        "#template average 4 weeks",
        "#template average 4 [ increase 10%]",
        "#template schedule [increase 5%]",
        "#goal \$10",
      )
    for (line in lines) assertThat(parseTemplate(line), name = line).isNull()
  }

  @Test
  fun `Rejects dates that don't exist`() {
    assertThat(parseTemplate("#template 500 by 2025-13")).isNull()
    assertThat(parseTemplate("#template 5 repeat every week starting 2025-02-30")).isNull()
  }

  @Test
  fun `Notes without templates have none`() {
    assertThat(parseTemplateNote("").templates).isEmpty()
    assertThat(parseTemplateNote("Not a template note\n#cleanup sink").templates).isEmpty()
  }

  @Test
  fun `Templates can follow other text on the line`() {
    assertThat(parseTemplateNote("test: #template 12").templates)
      .isEqualToList(Template.Simple(12.0, priority = 0))
  }

  @Test
  fun `Text directly above a template describes it`() {
    val note =
      """
      Ignored

      Line one
      Line two
      #template 10
      #template-2 20
      Not for a template
      #cleanup sink
      #goal 5
      """
        .trimIndent()

    assertThat(parseTemplateNote(note)).all {
      prop(ParsedTemplateNote::templates)
        .isEqualToList(
          Template.Simple(10.0, priority = 0, description = "Line one\nLine two"),
          Template.Simple(20.0, priority = 2),
          Template.LongTermGoal(5.0),
        )
      prop(ParsedTemplateNote::directiveLines).isEqualToList(4, 5, 8)
      prop(ParsedTemplateNote::descriptionLines).isEqualToList(2, 3)
    }
  }

  @Test
  fun `Unreadable lines are kept as errors`() {
    assertThat(parseTemplateNote("Why\n  #template broken").templates)
      .isEqualToList(
        Template.Invalid(
          line = "  #template broken",
          error = "Can't read this template",
          description = "Why",
        ),
      )
  }

  @Test
  fun `Percentage adjustments have limits`() {
    assertAdjustmentError("#template schedule Rent [increase 1001%]", percent = "1001")
    assertAdjustmentError("#template average 3 months [decrease 100%]", percent = "-100")
    assertThat(parseTemplateNote("#template average 3 [increase 1000%]").templates)
      .isEqualToList(
        Template.Average(3, adjustment = 1000.0, adjustmentType = Percent, priority = 0),
      )
  }

  private fun assertAdjustmentError(line: String, percent: String) {
    val error = "Invalid adjustment percentage ($percent%). Must be between -100% and 1000%"
    assertThat(parseTemplateNote(line).templates).isEqualToList(Template.Invalid(line, error))
  }

  private fun assertParses(line: String, expected: Template) =
    assertThat(parseTemplate(line), name = line).isEqualTo(expected)
}

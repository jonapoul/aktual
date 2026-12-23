package aktual.budget.list.vm

import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat
import app.cash.burst.Burst
import app.cash.burst.burstValues
import assertk.assertThat
import assertk.assertions.isEqualTo
import java.util.Locale
import kotlin.test.Test

// Ported from upstream's packages/desktop-client/src/util/budgetFormats.test.ts
// (actualbudget/actual#9976)
@Burst
class BudgetFormatsTest {
  @Test
  fun `Date format`(
    case: Pair<String, DateFormat> =
      burstValues(
        "en-US" to DateFormat.MmDdYyyy,
        "en-GB" to DateFormat.DdMmYyyy,
        "fr-FR" to DateFormat.DdMmYyyy,
        "de-DE" to DateFormat.DdMmYyyyDot,
        "nl-NL" to DateFormat.DdMmYyyyDash,
        "sv-SE" to DateFormat.YyyyMmDd,
        // Their separators aren't supported, so only the order is kept
        "ja-JP" to DateFormat.YyyyMmDd,
        "hu-HU" to DateFormat.YyyyMmDd,
      ),
  ) {
    assertThat(detect(case.first).dateFormat).isEqualTo(case.second)
  }

  @Test
  fun `Number format`(
    case: Pair<String, NumberFormat> =
      burstValues(
        "en-US" to NumberFormat.CommaDot,
        "en-GB" to NumberFormat.CommaDot,
        "de-DE" to NumberFormat.DotComma,
        "fr-FR" to NumberFormat.SpaceComma,
        "sv-SE" to NumberFormat.SpaceComma,
        "de-CH" to NumberFormat.ApostropheDot,
        "en-IN" to NumberFormat.CommaDotIn,
      ),
  ) {
    assertThat(detect(case.first).numberFormat).isEqualTo(case.second)
  }

  @Test
  fun `First day of the week`(
    case: Pair<String, FirstDayOfWeek> =
      burstValues(
        "en-US" to FirstDayOfWeek.Sunday,
        "en-GB" to FirstDayOfWeek.Monday,
        "de-DE" to FirstDayOfWeek.Monday,
        // Regions the language has no formats of its own for
        "en-RU" to FirstDayOfWeek.Monday,
        "de-US" to FirstDayOfWeek.Sunday,
      ),
  ) {
    assertThat(detect(case.first).firstDayOfWeek).isEqualTo(case.second)
  }

  @Test
  fun `Every format for a locale`() {
    assertThat(detect("de-DE")).isEqualTo(BudgetFormats(DdMmYyyyDot, DotComma, Monday))
  }

  @Test
  fun `Defaults for a locale it can't read`() {
    assertThat(detect("not a locale")).isEqualTo(BudgetFormats())
  }

  private fun detect(tag: String) = detectBudgetFormats(Locale.forLanguageTag(tag))
}

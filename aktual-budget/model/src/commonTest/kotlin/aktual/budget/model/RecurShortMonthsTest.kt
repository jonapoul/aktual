package aktual.budget.model

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDate.Companion.parse

// Ported from upstream's packages/loot-core/src/shared/schedules.test.ts (actualbudget/actual#9225)
class RecurShortMonthsTest {
  @Test
  fun `Clamps day 31 to the last day of shorter months`() {
    val config = monthly("2024-01-31", day(31))
    assertThat(config.occurrencesAfter("2024-01-30", 7))
      .containsExactly(
        "2024-01-31",
        "2024-02-29",
        "2024-03-31",
        "2024-04-30",
        "2024-05-31",
        "2024-06-30",
        "2024-07-31",
      )
  }

  @Test
  fun `Clamps day 31 to Feb 28 in a non-leap year`() {
    val config = monthly("2023-01-31", day(31))
    assertThat(config.occurrencesAfter("2023-01-30", 2)).containsExactly("2023-01-31", "2023-02-28")
  }

  @Test
  fun `Clamps day 30 without overshooting to day 31`() {
    val config = monthly("2024-01-30", day(30))
    assertThat(config.occurrencesAfter("2024-01-29", 3))
      .containsExactly("2024-01-30", "2024-02-29", "2024-03-30")
  }

  @Test
  fun `Produces a single Feb 29 occurrence for day 29 in a leap year`() {
    val config = monthly("2024-01-29", day(29))
    assertThat(config.occurrencesAfter("2024-01-28", 3))
      .containsExactly("2024-01-29", "2024-02-29", "2024-03-29")
  }

  @Test
  fun `Clamps day 29 to Feb 28 in a non-leap year`() {
    val config = monthly("2023-01-29", day(29))
    assertThat(config.occurrencesAfter("2023-01-28", 2)).containsExactly("2023-01-29", "2023-02-28")
  }

  @Test
  fun `Keeps the exact occurrence count for day 31 with after n occurrences`() {
    val config = monthly("2024-01-31", day(31)).limitedTo(3)
    assertThat(config.occurrencesAfter("2024-01-30", 4))
      .containsExactly("2024-01-31", "2024-02-29", "2024-03-31")
  }

  @Test
  fun `Clamps short months and keeps the exact count for day 30 with after n occurrences`() {
    val config = monthly("2024-01-30", day(30)).limitedTo(12)
    val dates = config.occurrencesAfter("2024-01-29", 12)
    assertThat(listOf(dates.size, dates[1], dates[11]).map(Any::toString))
      .containsExactly("12", "2024-02-29", "2024-12-30")
  }

  @Test
  fun `Bounds the clamped schedule by the end date`() {
    val config = monthly("2024-01-31", day(31)).endingOn("2024-06-15")
    assertThat(config.occurrencesAfter("2024-01-30", 6))
      .containsExactly("2024-01-31", "2024-02-29", "2024-03-31", "2024-04-30", "2024-05-31")
  }

  @Test
  fun `Bounds mixed days by the combined count with after n occurrences`() {
    val config = monthly("2024-01-01", day(15), day(31)).limitedTo(3)
    assertThat(config.occurrencesAfter("2023-12-31", 5))
      .containsExactly("2024-01-15", "2024-01-31", "2024-02-15")
  }

  @Test
  fun `Bounds the short month fallback by the end date`() {
    val config = monthly("2024-01-01", day(30), day(31)).endingOn("2024-06-15")
    assertThat(config.occurrencesAfter("2023-12-31", 9))
      .containsExactly(
        "2024-01-30",
        "2024-01-31",
        "2024-02-29",
        "2024-03-30",
        "2024-03-31",
        "2024-04-30",
        "2024-05-30",
        "2024-05-31",
      )
  }

  @Test
  fun `Combines days 30 and 31 with a single clamped Feb occurrence`() {
    val config = monthly("2024-01-01", day(30), day(31))
    assertThat(config.occurrencesAfter("2023-12-31", 3))
      .containsExactly("2024-01-30", "2024-01-31", "2024-02-29")
    assertThat(config.occurrencesAfter("2024-03-31", 1)).containsExactly("2024-04-30")
  }

  @Test
  fun `Keeps the last day pattern unchanged`() {
    assertThat(monthly("2023-01-31", day(-1)).occurrencesAfter("2023-01-30", 2))
      .containsExactly("2023-01-31", "2023-02-28")
    assertThat(monthly("2024-01-31", day(-1)).occurrencesAfter("2024-01-30", 2))
      .containsExactly("2024-01-31", "2024-02-29")
  }

  // Upstream checks these build a single rule, so the last day isn't added twice
  @Test
  fun `Merges the last day with other days`() {
    val with31 = monthly("2024-01-31", day(-1), day(31))
    assertThat(with31.occurrencesAfter("2024-01-30", 4))
      .containsExactly("2024-01-31", "2024-02-29", "2024-03-31", "2024-04-30")
    assertThat(with31.usesLastDayOfShortMonths()).isFalse()

    val with15 = monthly("2024-01-31", day(-1), day(15))
    assertThat(with15.occurrencesAfter("2024-01-30", 3))
      .containsExactly("2024-01-31", "2024-02-15", "2024-02-29")
    assertThat(with15.usesLastDayOfShortMonths()).isFalse()
  }

  @Test
  fun `Unions day and weekday patterns without duplicates`() {
    val config = monthly("2024-01-29", day(29), RecurPattern(value = 1, type = Friday))
    assertThat(config.occurrencesAfter("2024-01-28", 4))
      .containsExactly("2024-01-29", "2024-02-02", "2024-02-29", "2024-03-01")
  }

  @Test
  fun `Clamps the first occurrence when the schedule starts mid-month`() {
    val config = monthly("2025-02-15", day(30))
    assertThat(config.occurrencesAfter("2025-02-14", 1)).containsExactly("2025-02-28")
  }

  @Test
  fun `Clamps day 31 on an every-other-month interval`() {
    val config = monthly("2023-12-31", day(31)).copy(interval = 2)
    assertThat(config.occurrencesAfter("2023-12-30", 3))
      .containsExactly("2023-12-31", "2024-02-29", "2024-04-30")
  }

  @Test
  fun `Day 30 on an every-other-month grid that never reaches a short month`() {
    val config = monthly("2026-09-30", day(30)).copy(interval = 2)
    assertThat(config.occurrencesAfter("2026-09-29", 4))
      .containsExactly("2026-09-30", "2026-11-30", "2027-01-30", "2027-03-30")
  }

  @Test
  fun `Keeps the Feb fallback when the interval grid visits February`() {
    val config = monthly("2027-02-28", day(30)).copy(interval = 2)
    assertThat(config.occurrencesAfter("2027-02-27", 3))
      .containsExactly("2027-02-28", "2027-04-30", "2027-06-30")
  }

  @Test
  fun `Clamps day 31 on an every-other-month grid anchored in October`() {
    val config = monthly("2026-10-31", day(31)).copy(interval = 2)
    assertThat(config.occurrencesAfter("2026-10-30", 4))
      .containsExactly("2026-10-31", "2026-12-31", "2027-02-28", "2027-04-30")
  }

  @Test
  fun `Reaches February through year wraparound on a wide interval grid`() {
    val config = monthly("2026-04-30", day(30)).copy(interval = 10)
    assertThat(config.occurrencesAfter("2026-04-29", 4))
      .containsExactly("2026-04-30", "2027-02-28", "2027-12-30", "2028-10-30")
  }

  @Test
  fun `Deduplicates the leap day on a wide interval grid`() {
    val config = monthly("2027-04-29", day(29)).copy(interval = 10)
    assertThat(config.occurrencesAfter("2027-04-28", 3))
      .containsExactly("2027-04-29", "2028-02-29", "2028-12-29")
  }

  @Test
  fun `Clamps a bare monthly schedule starting on day 31`() {
    val config = monthly("2026-10-31")
    assertThat(config.occurrencesAfter("2026-10-30", 4))
      .containsExactly("2026-10-31", "2026-11-30", "2026-12-31", "2027-01-31")
  }

  @Test
  fun `Clamps a bare monthly schedule starting on day 30 without overshooting`() {
    val config = monthly("2024-01-30")
    assertThat(config.occurrencesAfter("2024-01-29", 3))
      .containsExactly("2024-01-30", "2024-02-29", "2024-03-30")
  }

  @Test
  fun `Keeps a bare monthly schedule on day 28 as it was`() {
    val config = monthly("2023-02-28")
    assertThat(config.occurrencesAfter("2023-02-27", 3))
      .containsExactly("2023-02-28", "2023-03-28", "2023-04-28")
    assertThat(config.usesLastDayOfShortMonths()).isFalse()
  }

  @Test
  fun `Keeps the exact count for a bare monthly schedule on day 30`() {
    val config = monthly("2024-01-30").limitedTo(3)
    assertThat(config.occurrencesAfter("2024-01-29", 4))
      .containsExactly("2024-01-30", "2024-02-29", "2024-03-30")
  }

  @Test
  fun `Keeps the exact count for a bare monthly schedule on day 31`() {
    val config = monthly("2024-01-31").limitedTo(3)
    assertThat(config.occurrencesAfter("2024-01-30", 4))
      .containsExactly("2024-01-31", "2024-02-29", "2024-03-31")
  }

  @Test
  fun `Clamps short months across a wide interval with the exact count`() {
    val config = monthly("2026-09-30", day(30)).copy(interval = 5).limitedTo(3)
    assertThat(config.occurrencesAfter("2026-09-29", 4))
      .containsExactly("2026-09-30", "2027-02-28", "2027-07-30")
  }

  @Test
  fun `Counts a leap day occurrence once in count mode`() {
    val config = monthly("2024-01-29", day(29)).limitedTo(3)
    assertThat(config.occurrencesAfter("2024-01-28", 4))
      .containsExactly("2024-01-29", "2024-02-29", "2024-03-29")
  }

  @Test
  fun `Weekday-only patterns don't use the last day of short months`() {
    val config = monthly("2024-01-31", RecurPattern(value = 1, type = Friday))
    assertThat(config.usesLastDayOfShortMonths()).isFalse()
  }

  @Test
  fun `Days from 29 use the last day of short months`() {
    assertThat(monthly("2024-01-01", day(30), day(31)).usesLastDayOfShortMonths()).isTrue()
    assertThat(monthly("2024-01-29", day(29)).limitedTo(5).usesLastDayOfShortMonths()).isTrue()
    assertThat(monthly("2024-01-31", day(31)).usesLastDayOfShortMonths()).isTrue()
    assertThat(monthly("2024-01-31").usesLastDayOfShortMonths()).isTrue()
  }

  @Test
  fun `Reports whether the interval grid reaches a short month`() {
    assertThat(monthly("2026-09-30", day(30)).copy(interval = 2).usesLastDayOfShortMonths())
      .isFalse()
    assertThat(monthly("2027-02-28", day(30)).copy(interval = 2).usesLastDayOfShortMonths())
      .isTrue()
    assertThat(monthly("2026-04-30", day(30)).copy(interval = 10).usesLastDayOfShortMonths())
      .isTrue()
    assertThat(monthly("2027-02-28", day(30)).copy(interval = 24).usesLastDayOfShortMonths())
      .isTrue()
    assertThat(monthly("2024-01-30", day(30)).usesLastDayOfShortMonths()).isTrue()
    assertThat(monthly("2024-01-30", day(30)).limitedTo(5).usesLastDayOfShortMonths()).isTrue()
  }

  @Test
  fun `Yearly Feb 29 falls back to Feb 28 in non-leap years`() {
    assertThat(yearly("2028-02-29").occurrencesAfter("2028-02-28", 4))
      .containsExactly("2028-02-29", "2029-02-28", "2030-02-28", "2031-02-28")
  }

  @Test
  fun `Yearly Feb 29 keeps the every-other-year grid across non-leap years`() {
    assertThat(yearly("2028-02-29").copy(interval = 2).occurrencesAfter("2028-02-28", 3))
      .containsExactly("2028-02-29", "2030-02-28", "2032-02-29")
  }

  @Test
  fun `Yearly Feb 29 keeps the exact occurrence count`() {
    assertThat(yearly("2028-02-29").limitedTo(3).occurrencesAfter("2028-02-28", 4))
      .containsExactly("2028-02-29", "2029-02-28", "2030-02-28")
  }

  @Test
  fun `Yearly schedules not on Feb 29 are unchanged`() {
    assertThat(yearly("2028-05-15").occurrencesAfter("2028-05-14", 3))
      .containsExactly("2028-05-15", "2029-05-15", "2030-05-15")
    assertThat(yearly("2028-02-28").occurrencesAfter("2028-02-27", 3))
      .containsExactly("2028-02-28", "2029-02-28", "2030-02-28")
  }

  private fun RecurConfig.occurrencesAfter(after: String, count: Int): List<String> {
    val dates = mutableListOf<LocalDate>()
    var cursor = parse(after)
    repeat(count) {
      val next = nextDateAfter(cursor) ?: return dates.map(LocalDate::toString)
      dates += next
      cursor = next
    }
    return dates.map(LocalDate::toString)
  }

  private fun RecurConfig.limitedTo(count: Int) =
    copy(endMode = AfterNOccurrences, endOccurrences = count)

  private fun RecurConfig.endingOn(date: String) = copy(endMode = OnDate, endDate = parse(date))

  private fun monthly(start: String, vararg patterns: RecurPattern) =
    RecurConfig(frequency = Monthly, start = parse(start), patterns = patterns.toList())

  private fun yearly(start: String) =
    RecurConfig(frequency = Yearly, start = parse(start), patterns = emptyList())

  private fun day(value: Int) = RecurPattern(value = value, type = Day)
}

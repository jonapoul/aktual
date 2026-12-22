package aktual.budget.reports.vm

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.YearMonth

class ReportDefaultsTest {
  @Test
  fun `Cash flow defaults to this month with the balance shown`() {
    assertThat(CashFlowReportMeta(name = "Cash").withDefaults(CURRENT))
      .isEqualTo(
        CashFlowReportMeta(
          name = "Cash",
          conditions = emptyList(),
          conditionsOp = And,
          timeFrame = TimeFrame(CURRENT, CURRENT, SlidingWindow),
          showBalance = true,
        ),
      )
  }

  @Test
  fun `Calendar defaults to the full range`() {
    assertThat(CalendarReportMeta().withDefaults(CURRENT))
      .isEqualTo(
        CalendarReportMeta(
          conditions = emptyList(),
          conditionsOp = And,
          timeFrame = TimeFrame(CURRENT, CURRENT, Full),
        ),
      )
  }

  @Test
  fun `Age of money defaults to the last six months, monthly`() {
    assertThat(
        AgeOfMoneyReportMeta(granularity = Unknown).withDefaults(CURRENT),
      )
      .isEqualTo(
        AgeOfMoneyReportMeta(
          conditions = emptyList(),
          conditionsOp = And,
          timeFrame = TimeFrame(YearMonth(2025, 8), CURRENT, SlidingWindow),
          granularity = Monthly,
        ),
      )
  }

  @Test
  fun `Crossover defaults to ten years up to last month`() {
    assertThat(CrossoverReportMeta(projectionType = Unknown).withDefaults(CURRENT))
      .isEqualTo(
        CrossoverReportMeta(
          timeFrame = TimeFrame(YearMonth(2016, 1), YearMonth(2025, 12), Full),
          safeWithdrawalRate = 0.04,
          projectionType = Hampel,
          showHiddenCategories = false,
          expenseAdjustmentFactor = 1.0,
        ),
      )
  }

  @Test
  fun `Balance forecast defaults to the next twelve months of schedules`() {
    assertThat(BalanceForecastReportMeta().withDefaults(CURRENT))
      .isEqualTo(
        BalanceForecastReportMeta(
          conditions = emptyList(),
          conditionsOp = And,
          timeFrame = TimeFrame(YearMonth(2026, 1), YearMonth(2026, 12), Static),
          granularity = Monthly,
          source = Schedules,
        ),
      )
  }

  @Test
  fun `Spending defaults to this month against last month, live`() {
    assertThat(SpendingReportMeta(mode = Unknown).withDefaults(CURRENT))
      .isEqualTo(
        SpendingReportMeta(
          conditions = emptyList(),
          conditionsOp = And,
          compare = "2026-01",
          compareTo = "2025-12",
          isLive = true,
          mode = SingleMonth,
          averageRange = SpendingAverageRange.LastMonths(3),
        ),
      )
  }

  @Test
  fun `Live spending average keeps the gap for single month mode`() {
    val meta = SpendingReportMeta(mode = Average, compare = "2025-06", compareTo = "2025-03")
    val defaults = meta.withDefaults(CURRENT) as SpendingReportMeta
    assertThat(defaults.compare to defaults.compareTo).isEqualTo("2026-01" to "2025-10")
  }

  @Test
  fun `Saved settings are kept`() {
    val meta =
      CashFlowReportMeta(
        conditions = emptyList(),
        conditionsOp = Or,
        timeFrame = TimeFrame(YearMonth(2024, 1), YearMonth(2024, 3), Static),
        showBalance = false,
      )
    assertThat(meta.withDefaults(CURRENT)).isEqualTo(meta)
  }

  private companion object {
    val CURRENT = YearMonth(2026, 1)
  }
}

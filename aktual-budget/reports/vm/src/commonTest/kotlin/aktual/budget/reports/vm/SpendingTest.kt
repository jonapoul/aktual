package aktual.budget.reports.vm

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.YearMonth

class SpendingTest {
  @Test
  fun `Average range covers the months before the compared month`() {
    assertThat(SpendingAverageRange.LastMonths(3).resolve(JUNE, earliest = null))
      .containsExactly(YearMonth(2026, 3), YearMonth(2026, 4), YearMonth(2026, 5))
    assertThat(null.resolve(JUNE, earliest = null))
      .isEqualTo(SpendingAverageRange.Default.resolve(JUNE, null))
  }

  @Test
  fun `Year to date average starts in January`() {
    assertThat(SpendingAverageRange.YearToDate.resolve(YearMonth(2026, 3), earliest = null))
      .containsExactly(YearMonth(2026, 1), YearMonth(2026, 2))
    assertThat(SpendingAverageRange.YearToDate.resolve(YearMonth(2026, 1), earliest = null))
      .isEmpty()
  }

  @Test
  fun `All time average starts at the earliest transaction`() {
    assertThat(SpendingAverageRange.AllTime.resolve(JUNE, earliest = YearMonth(2026, 4)))
      .containsExactly(YearMonth(2026, 4), YearMonth(2026, 5))
    assertThat(SpendingAverageRange.AllTime.resolve(JUNE, earliest = null)).isEmpty()
    assertThat(SpendingAverageRange.AllTime.resolve(JUNE, earliest = JUNE)).isEmpty()
  }

  @Test
  fun `Missing months compare this month with last month`() {
    assertThat(SpendingReportMeta().resolveMonths(JUNE))
      .isEqualTo(SpendingMonths(JUNE, YearMonth(2026, 5)))
  }

  @Test
  fun `Missing compare to defaults to the month before compare`() {
    val meta = SpendingReportMeta(compare = "2026-02", isLive = false)
    assertThat(meta.resolveMonths(JUNE))
      .isEqualTo(SpendingMonths(YearMonth(2026, 2), YearMonth(2026, 1)))
  }

  @Test
  fun `Live single month keeps the gap between the months`() {
    val meta = SpendingReportMeta(compare = "2025-12", compareTo = "2025-09")
    assertThat(meta.resolveMonths(JUNE)).isEqualTo(SpendingMonths(JUNE, YearMonth(2026, 3)))
  }

  @Test
  fun `Static budget and average modes keep the saved month`() {
    for (mode in listOf<SpendingMode>(Budget, Average)) {
      val meta = SpendingReportMeta(mode = mode, compare = "2026-02", isLive = false)
      assertThat(meta.resolveMonths(JUNE).compare).isEqualTo(YearMonth(2026, 2))
    }
  }

  @Test
  fun `Live budget and average modes chart this month`() {
    for (mode in listOf<SpendingMode>(Budget, Average)) {
      val meta = SpendingReportMeta(mode = mode, compare = "2026-02", compareTo = "2025-01")
      assertThat(meta.resolveMonths(JUNE)).isEqualTo(SpendingMonths(JUNE, JUNE))
    }
  }

  @Test
  fun `Going static keeps the charted month`() {
    val meta = SpendingReportMeta(mode = Average, compare = "2026-02", compareTo = "2026-01")
    assertThat(meta.withDateRangeMode(Static, JUNE))
      .isEqualTo(meta.copy(compare = "2026-06", isLive = false))
  }

  @Test
  fun `Going live slides the months to this month`() {
    val meta = SpendingReportMeta(compare = "2026-02", compareTo = "2025-12", isLive = false)
    assertThat(meta.withDateRangeMode(Live, JUNE))
      .isEqualTo(SpendingReportMeta(compare = "2026-06", compareTo = "2026-04", isLive = true))
  }

  @Test
  fun `Picking the compared month pins the report`() {
    val meta = SpendingReportMeta(compare = "2026-06", compareTo = "2026-05", isLive = true)
    assertThat(meta.withCompare(YearMonth(2026, 2)))
      .isEqualTo(meta.copy(compare = "2026-02", isLive = false))
  }

  @Test
  fun `Picking the month to compare to stays live`() {
    val meta = SpendingReportMeta(compare = "2026-06", compareTo = "2026-05", isLive = true)
    assertThat(meta.withCompareTo(YearMonth(2025, 6), JUNE))
      .isEqualTo(meta.copy(compareTo = "2025-06"))
  }

  @Test
  fun `Picking a future month to compare to pins the report`() {
    val meta = SpendingReportMeta(compare = "2026-06", compareTo = "2026-05", isLive = true)
    val edited = meta.withCompareTo(YearMonth(2026, 8), JUNE)
    assertThat(edited).isEqualTo(meta.copy(compareTo = "2026-08", isLive = false))
    assertThat(edited.resolveMonths(JUNE)).isEqualTo(SpendingMonths(JUNE, YearMonth(2026, 8)))
  }

  private companion object {
    val JUNE = YearMonth(2026, 6)
  }
}

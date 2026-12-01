package aktual.budget.reports.components

import aktual.budget.model.Amount
import aktual.theme.Colors
import androidx.compose.ui.geometry.Offset
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test

class CustomDonutChartTest {
  private val theme = Colors.Fallback

  @Test
  fun `Donut intervals take the qualitative colours`() {
    val data = previewCustomData(DonutGraph, Interval, Payment)
    val bars = customBars(data, names = List(data.intervals.size) { "$it" }, theme)
    assertThat(bars.map { it.color }).isEqualTo((0..5).map { theme.qualitative(it) })
  }

  @Test
  fun `Debts are kept, since they're drawn positive`() {
    val slices = listOf(bar("A", -10), bar("B", -5)).donutSlices(Debts)
    assertThat(slices.map { it.name }).containsExactly("A", "B")
  }

  @Test
  fun `Negative and empty totals are left out`() {
    val slices = listOf(bar("A", 10), bar("B", -5), bar("C", 0), bar("D", 3)).donutSlices(Total)
    assertThat(slices.map { it.name }).containsExactly("A", "D")
  }

  @Test
  fun `Taps find slices clockwise from the start angle`() {
    val center = Offset(0f, 0f)
    val values = listOf(1.0, 1.0, 1.0, 1.0)
    // From 12 o'clock, the quarters run top right, bottom right, bottom left, top left
    assertThat(sliceAt(Offset(1f, -1f), center, values, startAngle = -90f)).isEqualTo(0)
    assertThat(sliceAt(Offset(1f, 1f), center, values, startAngle = -90f)).isEqualTo(1)
    assertThat(sliceAt(Offset(-1f, 1f), center, values, startAngle = -90f)).isEqualTo(2)
    assertThat(sliceAt(Offset(-1f, -1f), center, values, startAngle = -90f)).isEqualTo(3)
  }

  @Test
  fun `Rotating the donut moves which slice is tapped`() {
    val center = Offset(0f, 0f)
    val values = listOf(1.0, 1.0, 1.0, 1.0)
    // Starting from 3 o'clock, the first quarter is bottom right
    assertThat(sliceAt(Offset(1f, 1f), center, values, startAngle = 0f)).isEqualTo(0)
    assertThat(sliceAt(Offset(1f, -1f), center, values, startAngle = 0f)).isEqualTo(3)
    // A start past a full turn wraps around
    assertThat(sliceAt(Offset(1f, 1f), center, values, startAngle = 360f)).isEqualTo(0)
  }

  private fun bar(name: String, amount: Int) = CustomBar(name, Amount(amount.toDouble()), Red)
}

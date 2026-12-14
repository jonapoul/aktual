package aktual.budget.reports.vm.dashboard

import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.MarkdownReportMeta
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test

class DashboardGridTest {
  @Test
  fun `Widgets keep their place when nothing is above them`() {
    val grid = dashboardGrid(listOf(item(A, x = 0, y = 0), item(B, x = 4, y = 0, width = 8)))

    assertThat(grid.placements)
      .containsExactly(place(A, col = 0, row = 0), place(B, col = 4, row = 0, span = 8))
    assertThat(grid.rows).isEqualTo(2)
  }

  @Test
  fun `Empty rows above a widget are closed`() {
    val grid = dashboardGrid(listOf(item(A, x = 0, y = 0), item(B, x = 0, y = 7)))

    assertThat(grid.placements)
      .containsExactly(place(A, col = 0, row = 0), place(B, col = 0, row = 2))
    assertThat(grid.rows).isEqualTo(4)
  }

  @Test
  fun `A widget beside a gap moves up to the top`() {
    val grid = dashboardGrid(listOf(item(A, x = 0, y = 0), item(B, x = 4, y = 3)))

    assertThat(grid.placements)
      .containsExactly(place(A, col = 0, row = 0), place(B, col = 4, row = 0))
  }

  @Test
  fun `A widget doesn't jump over another one above it`() {
    val grid =
      dashboardGrid(
        listOf(item(A, x = 0, y = 0, height = 1), item(B, x = 0, y = 1), item(C, x = 0, y = 5)),
      )

    assertThat(grid.placements)
      .containsExactly(
        place(A, col = 0, row = 0, depth = 1),
        place(B, col = 0, row = 1),
        place(C, col = 0, row = 3),
      )
  }

  @Test
  fun `Overlapping widgets are pushed down`() {
    val grid = dashboardGrid(listOf(item(A, x = 0, y = 0), item(B, x = 2, y = 1)))

    assertThat(grid.placements)
      .containsExactly(place(A, col = 0, row = 0), place(B, col = 2, row = 2))
  }

  @Test
  fun `Widgets past the right edge are moved inside it`() {
    val grid = dashboardGrid(listOf(item(A, x = 10, y = 0), item(B, x = 0, y = 2, width = 20)))

    assertThat(grid.placements)
      .containsExactly(place(A, col = 8, row = 0), place(B, col = 0, row = 2, span = 12))
  }

  @Test
  fun `Missing sizes use the defaults`() {
    val grid = dashboardGrid(listOf(item(A, x = 0, y = 0, width = 0, height = 0)))

    assertThat(grid.placements).containsExactly(place(A, col = 0, row = 0, span = 4, depth = 2))
  }

  @Test
  fun `Placements keep the order of the items`() {
    val grid = dashboardGrid(listOf(item(B, x = 4, y = 2), item(A, x = 0, y = 0)))

    assertThat(grid.placements)
      .containsExactly(place(B, col = 4, row = 0), place(A, col = 0, row = 0))
  }

  @Test
  fun `No items means no rows`() {
    assertThat(dashboardGrid(emptyList()).rows).isEqualTo(0)
  }

  private fun item(id: WidgetId, x: Int, y: Int, width: Int = 4, height: Int = 2) =
    DashboardItem(id, x, y, MarkdownReportMeta(), width, height)

  private fun place(id: WidgetId, col: Int, row: Int, span: Int = 4, depth: Int = 2) =
    GridPlacement(id, col, row, span, depth)

  private companion object {
    val A = WidgetId("a")
    val B = WidgetId("b")
    val C = WidgetId("c")
  }
}

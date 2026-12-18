package aktual.budget.reports.vm.dashboard

import aktual.budget.db.dao.DashboardDao.Companion.DEFAULT_HEIGHT
import aktual.budget.db.dao.DashboardDao.Companion.DEFAULT_WIDTH
import aktual.budget.db.dao.DashboardDao.Companion.MAX_WIDTH
import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.WidgetBox
import aktual.budget.reports.vm.dashboard.DashboardGrid.Companion.COLUMNS
import aktual.budget.reports.vm.reorderLayout
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Immutable
data class GridPlacement(
  val id: WidgetId,
  val col: Int,
  val row: Int,
  val span: Int,
  val depth: Int,
)

@Immutable
value class DashboardGrid(val placements: ImmutableList<GridPlacement>, val rows: Int) {
  companion object {
    const val COLUMNS = MAX_WIDTH.toInt()
  }
}

// Where the browser's react-grid-layout shows each widget: kept inside the 12 columns, then
// compacted upwards in reading order, so empty rows above a widget aren't shown
fun dashboardGrid(items: List<DashboardItem>): DashboardGrid {
  val placed = mutableListOf<GridPlacement>()
  val sorted = items.map { it.bounded() }.sortedWith(compareBy({ it.row }, { it.col }))
  for (item in sorted) {
    var box = item
    while (box.row > 0 && placed.none { it overlaps box }) box = box.copy(row = box.row - 1)
    // Moving up by one row can land on a widget, so step back down below whatever it hits
    while (true) {
      val hit = placed.firstOrNull { it overlaps box } ?: break
      box = box.copy(row = hit.row + hit.depth)
    }
    placed += box
  }
  val byId = placed.associateBy { it.id }
  return DashboardGrid(
    placements = items.map { byId.getValue(it.id) }.toImmutableList(),
    rows = placed.maxOfOrNull { it.row + it.depth } ?: 0,
  )
}

// Where the widgets go once [order] is saved: DashboardSync moves them into each other's slots with
// the same reorderLayout
fun dashboardGrid(items: List<DashboardItem>, order: List<WidgetId>): DashboardGrid {
  val moved = reorderLayout(items.map { it.box() }, order).associateBy { it.id }
  val reordered = items.map { item ->
    val box = moved[item.id] ?: return@map item
    item.copy(x = box.x.toInt(), y = box.y.toInt())
  }
  return dashboardGrid(reordered)
}

// Like DashboardSync, which reads missing sizes as the defaults
private fun DashboardItem.box() =
  WidgetBox(
    id = id,
    x = x.toLong(),
    y = y.toLong(),
    width = if (width <= 0) DEFAULT_WIDTH else width.toLong(),
    height = if (height <= 0) DEFAULT_HEIGHT else height.toLong(),
  )

private fun DashboardItem.bounded(): GridPlacement {
  val span = if (width <= 0) DEFAULT_WIDTH.toInt() else width.coerceAtMost(COLUMNS)
  val depth = if (height <= 0) DEFAULT_HEIGHT.toInt() else height
  return GridPlacement(
    id = id,
    col = x.coerceIn(0, COLUMNS - span),
    row = y.coerceAtLeast(0),
    span = span,
    depth = depth,
  )
}

private infix fun GridPlacement.overlaps(other: GridPlacement): Boolean =
  col < other.col + other.span &&
    other.col < col + span &&
    row < other.row + other.depth &&
    other.row < row + depth

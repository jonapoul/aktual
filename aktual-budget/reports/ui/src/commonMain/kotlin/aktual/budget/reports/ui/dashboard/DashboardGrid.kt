package aktual.budget.reports.ui.dashboard

import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.dashboard.DashboardGrid
import aktual.budget.reports.vm.dashboard.DashboardGrid.Companion.COLUMNS
import aktual.budget.reports.vm.dashboard.GridPlacement
import aktual.core.ui.Dimens
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList

/**
 * Lays out [content] on the dashboard's 12 column grid. Each child must have a [layoutId] of its
 * widget's [WidgetId], and is sized and placed by that widget's [GridPlacement]. The [dragged] card
 * is drawn at [dragPosition] instead, on top of the others. [onPlaced] gets each card's slot
 */
@Composable
internal fun DashboardGridLayout(
  grid: DashboardGrid,
  modifier: Modifier = Modifier,
  dragged: WidgetId? = null,
  dragPosition: () -> IntOffset = { Zero },
  onPlaced: (Map<WidgetId, IntRect>, LayoutCoordinates?) -> Unit = { _, _ -> },
  content: @Composable () -> Unit,
) {
  val byId = remember(grid) { grid.placements.associateBy { it.id } }
  Layout(content = content, modifier = modifier) { measurables, constraints ->
    val gap = Dimens.ListItemSpacing.roundToPx()
    val rowHeight = GridRowHeight.roundToPx()
    val width = constraints.maxWidth
    val cellWidth = (width - gap * (COLUMNS - 1)).toFloat() / COLUMNS

    fun left(col: Int) = (col * (cellWidth + gap)).roundToInt()

    fun top(row: Int) = row * (rowHeight + gap)

    val placed = measurables.mapNotNull { measurable ->
      val placement = byId[measurable.layoutId as? WidgetId] ?: return@mapNotNull null
      val itemWidth = left(placement.col + placement.span) - gap - left(placement.col)
      val itemHeight = top(placement.depth) - gap
      placement to measurable.measure(Constraints.fixed(itemWidth, itemHeight))
    }

    val height = if (grid.rows == 0) 0 else top(grid.rows) - gap
    layout(width, height) {
      val slots = placed.associate { (placement, placeable) ->
        val topLeft = IntOffset(left(placement.col), top(placement.row))
        placement.id to IntRect(topLeft, IntSize(placeable.width, placeable.height))
      }
      onPlaced(slots, coordinates)
      placed.forEach { (placement, placeable) ->
        if (placement.id == dragged) {
          placeable.place(dragPosition(), zIndex = 1f)
        } else {
          placeable.place(slots.getValue(placement.id).topLeft)
        }
      }
    }
  }
}

// Shimmer cards while loading, three default sized ones to a row
internal fun loadingGrid(count: Int): DashboardGrid {
  val placements =
    List(count) { i ->
      GridPlacement(
        id = WidgetId("loading-$i"),
        col = i % LOADING_PER_ROW * LOADING_SPAN,
        row = i / LOADING_PER_ROW * LOADING_DEPTH,
        span = LOADING_SPAN,
        depth = LOADING_DEPTH,
      )
    }
  val rows = placements.maxOfOrNull { it.row + it.depth } ?: 0
  return DashboardGrid(placements.toImmutableList(), rows)
}

// Upstream's rowHeight, in browser pixels
private val GridRowHeight = 100.dp
private const val LOADING_PER_ROW = 3
private const val LOADING_SPAN = 4
private const val LOADING_DEPTH = 2

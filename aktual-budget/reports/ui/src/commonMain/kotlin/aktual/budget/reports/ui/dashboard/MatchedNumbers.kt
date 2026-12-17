package aktual.budget.reports.ui.dashboard

import aktual.budget.model.DashboardPageId
import aktual.budget.reports.components.MatchedNumberSizes
import aktual.budget.reports.components.ProvideMatchedNumber
import aktual.budget.reports.vm.SummaryData
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.dashboard.numberSizeMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

// Each page has its own sizes, as do the grid and the list since their cards are different sizes
@Composable
internal fun rememberMatchedNumberSizes(
  page: DashboardPageId?,
  items: ImmutableList<DashboardItem>?,
  isGrid: Boolean,
): MatchedNumberSizes {
  val sizes = remember(page, isGrid) { MatchedNumberSizes() }
  val members = remember(items) { items.orEmpty().matched().map { it.id }.toImmutableSet() }
  SideEffect(sizes, members) { sizes.setMembers(members) }
  LaunchedEffect(sizes, members.isEmpty()) { if (members.isNotEmpty()) sizes.settle() }
  return sizes
}

/**
 * Measures the matched summary cards without showing them. The list only composes the cards on
 * screen, but the shared size has to fit the others too, or the numbers would shrink while
 * scrolling. Must be as wide as the list's cards.
 */
@Composable
internal fun MatchedNumbersMeasurer(
  items: ImmutableList<DashboardItem>,
  observer: DashboardItemObserver,
  modifier: Modifier = Modifier,
) {
  val matched = remember(items) { items.matched().toImmutableList() }
  Layout(
    modifier = modifier.clearAndSetSemantics {},
    content = {
      matched.fastForEach { item -> key(item.id.value) { MeasuredNumber(item, observer) } }
    },
  ) { measurables, constraints ->
    val cardConstraints = Constraints(maxWidth = constraints.maxWidth)
    measurables.fastForEach { it.measure(cardConstraints) }
    layout(width = 0, height = 0) {}
  }
}

@Composable
private fun MeasuredNumber(item: DashboardItem, observer: DashboardItemObserver) {
  val flow = remember(item) { observer(item) }
  val data by flow.collectAsStateWithLifecycle(initialValue = null)
  val summary = data as? SummaryData ?: return
  ProvideMatchedNumber(item.id, LocalMatchedNumberSizes.current) {
    DashboardChart(data = summary, fillHeight = false, onAction = {})
  }
}

private fun List<DashboardItem>.matched(): List<DashboardItem> = filter {
  it.numberSizeMode == Matched
}

package aktual.budget.reports.ui.dashboard

import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.reports.components.string
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.Action.OpenItem
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.budget.reports.vm.search.SearchReportsGroup
import aktual.budget.reports.vm.search.SearchReportsItem
import aktual.budget.reports.vm.search.SearchReportsState
import aktual.budget.reports.vm.search.SearchReportsState.Results
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens.Large
import aktual.core.ui.Dimens.Medium
import aktual.core.ui.Dimens.Small
import aktual.core.ui.Dimens.VeryLarge
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.SearchMessage
import aktual.core.ui.blockClicks
import aktual.core.ui.rememberHighlighted
import aktual.core.ui.scrollbar
import aktual.core.ui.searchResultCard
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.persistentListOf

// Reports on every page matching the dashboard's search, shown in place of the current page
@Composable
internal fun DashboardSearchResults(
  query: String,
  state: SearchReportsState,
  listState: LazyListState,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) =
  when (state) {
    NoQuery -> Unit

    NoResults ->
      SearchMessage(
        modifier = modifier,
        icon = MaterialIcons.SearchOff,
        text = Strings.reportsSearchNoResults(query.trim()),
      )

    is Results ->
      ResultsList(modifier = modifier, results = state, listState = listState, onAction = onAction)
  }

@Composable
private fun ResultsList(
  results: Results,
  listState: LazyListState,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) =
  LazyColumn(modifier = modifier.fillMaxSize().scrollbar(listState), state = listState) {
    results.groups.forEach { group ->
      stickyHeader(key = "page-${group.page.id.value}") {
        GroupHeader(
          modifier = Modifier.animateItem().blockClicks(),
          page = group.page,
          count = group.items.size,
        )
      }

      items(group.items, key = { it.id.value }) { item ->
        ResultItem(
          modifier = Modifier.animateItem().padding(horizontal = Large, vertical = Medium),
          item = item,
          query = results.query,
          onClick = { onAction(OpenItem(item.id)) },
        )
      }
    }

    item(key = "bottom") { BottomSpacing() }
  }

@Composable
private fun GroupHeader(page: DashboardPage, count: Int, modifier: Modifier = Modifier) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .background(colors.backgroundPage)
        .padding(start = Large + VeryLarge, end = Large, top = VeryLarge, bottom = Medium),
    horizontalArrangement = Arrangement.spacedBy(Large),
    verticalAlignment = CenterVertically,
  ) {
    Text(text = page.displayName(), color = colors.textTertiary, style = typography.labelLarge)
    Text(text = count.toString(), color = colors.textTertiary, style = typography.labelSmall)
    HorizontalDivider(modifier = Modifier.weight(1f))
  }

@Composable
private fun ResultItem(
  item: SearchReportsItem,
  query: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val typeName = item.type.string()
  val subtitle = item.content?.takeIf { it.isNotBlank() } ?: typeName.takeIf { item.name != null }

  Column(
    modifier = modifier.searchResultCard(colors, onClick),
    verticalArrangement = Arrangement.spacedBy(Small),
  ) {
    Text(
      text = rememberHighlighted(item.name?.takeIf { it.isNotBlank() } ?: typeName, query),
      color = colors.tableText,
      style = typography.bodyLarge,
      maxLines = 1,
      overflow = Ellipsis,
    )

    if (subtitle != null) {
      Text(
        text = rememberHighlighted(subtitle, query),
        color = colors.textTertiary,
        style = typography.bodySmall,
        maxLines = 2,
        overflow = Ellipsis,
      )
    }
  }
}

@PortraitPreview
@Composable
private fun PreviewDashboardSearchResults(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    DashboardSearchResults(
      query = "net",
      state =
        Results(
          query = "net",
          groups =
            persistentListOf(
              SearchReportsGroup(
                page = DashboardPage(DashboardPageId("a"), "Main"),
                items =
                  persistentListOf(
                    SearchReportsItem(WidgetId("1"), NetWorth, name = "Net worth", content = null),
                    SearchReportsItem(
                      WidgetId("2"),
                      CashFlow,
                      name = "Net cash flow",
                      content = null,
                    ),
                  ),
              ),
              SearchReportsGroup(
                page = DashboardPage(DashboardPageId("b"), ""),
                items =
                  persistentListOf(
                    SearchReportsItem(
                      id = WidgetId("3"),
                      type = Markdown,
                      name = null,
                      content = "Keep an eye on net spending each month",
                    ),
                  ),
              ),
            ),
        ),
      listState = rememberLazyListState(),
      onAction = {},
    )
  }

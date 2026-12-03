package aktual.budget.reports.vm.search

import aktual.budget.db.Dashboard
import aktual.budget.db.dao.CustomReportsDao
import aktual.budget.db.dao.DashboardDao
import aktual.budget.model.CustomReportId
import aktual.budget.reports.vm.FormulaReportMeta
import aktual.budget.reports.vm.MarkdownReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItemDecoder
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.budget.reports.vm.dashboard.DashboardPages
import aktual.budget.reports.vm.dashboard.displayName
import aktual.budget.reports.vm.search.SearchReportsState.Results
import aktual.core.utils.snippet
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// Searches every dashboard page's reports, for the dashboard's search FAB
@Inject
internal class ReportsSearch(
  dashboardDao: DashboardDao,
  customReportsDao: CustomReportsDao,
  pages: DashboardPages,
  private val decoder: DashboardItemDecoder,
) {
  private val groups: Flow<List<SearchReportsGroup>> =
    combine(pages.all, dashboardDao.observeAll(), customReportsDao.observeNames(), ::mapGroups)

  // Only watches the reports while there's a query
  fun results(query: Flow<String>): Flow<SearchReportsState> =
    query
      .map { it.isNotBlank() }
      .distinctUntilChanged()
      .flatMapLatest { active ->
        if (active) combine(query, groups, ::search) else flowOf(SearchReportsState.NoQuery)
      }

  private fun mapGroups(
    pages: List<DashboardPage>,
    widgets: List<Dashboard>,
    customReportNames: Map<CustomReportId, String>,
  ): List<SearchReportsGroup> {
    val byPage = widgets.groupBy { it.dashboard_page_id }
    return pages.map { page ->
      val items =
        byPage[page.id].orEmpty().mapNotNull { widget ->
          val type = widget.type ?: return@mapNotNull null
          val item = decoder.decode(widget) ?: return@mapNotNull null
          val meta = item.meta
          SearchReportsItem(
            id = item.id,
            type = type,
            name = item.displayName(customReportNames),
            content =
              @Suppress("ElseCaseInsteadOfExhaustiveWhen")
              when (meta) {
                is MarkdownReportMeta -> meta.content.markdownToPlainText()
                is FormulaReportMeta -> meta.formula?.collapseWhitespace()
                else -> null
              },
          )
        }
      SearchReportsGroup(page, items.toImmutableList())
    }
  }

  private fun search(query: String, groups: List<SearchReportsGroup>): SearchReportsState {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return NoQuery

    val matching = groups.mapNotNull { group ->
      val items =
        group.items
          .filter { it.matches(trimmed) }
          .map { item -> item.copy(content = item.content?.let { snippet(it, trimmed) }) }
      if (items.isEmpty()) null else group.copy(items = items.toImmutableList())
    }

    return if (matching.isEmpty()) {
      NoResults
    } else {
      Results(trimmed, matching.toImmutableList())
    }
  }

  private fun SearchReportsItem.matches(query: String): Boolean {
    val typeQuery = query.filterNot { it.isWhitespace() || it == '-' }
    return name?.contains(query, ignoreCase = true) == true ||
      content?.contains(query, ignoreCase = true) == true ||
      typeQuery.isNotEmpty() && type.name.contains(typeQuery, ignoreCase = true)
  }
}

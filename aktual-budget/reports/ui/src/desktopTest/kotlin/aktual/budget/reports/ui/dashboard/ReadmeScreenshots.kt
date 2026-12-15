package aktual.budget.reports.ui.dashboard

import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.reports.components.PREVIEW_AGE_OF_MONEY_DATA
import aktual.budget.reports.components.PREVIEW_CASH_FLOW_DATA
import aktual.budget.reports.components.PREVIEW_CASH_FLOW_META
import aktual.budget.reports.components.PREVIEW_NET_WORTH_DATA
import aktual.budget.reports.components.PREVIEW_NET_WORTH_META
import aktual.budget.reports.vm.AgeOfMoneyReportMeta
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.ReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.flowOf

class ReadmeScreenshots {
  @Test
  fun dashboard() =
    readmeScreenshot(
      "feature_reports_dashboard",
      budgetName = Demo.BUDGET_NAME,
      colors = DarkColors,
    ) {
      // Charts build their models synchronously in inspection mode, like in a preview. Otherwise
      // they build on a background dispatcher that the test can't wait for
      CompositionLocalProvider(LocalInspectionMode provides true) {
        ReportsDashboardScaffold(
          pages = PAGES,
          selectedPage = PAGES.first(),
          items = WIDGETS.keys.toPersistentList(),
          pinnedIds = persistentSetOf(),
          canPin = true,
          observer = { item -> flowOf(WIDGETS.getValue(item)) },
          onAction = {},
          // The screenshot is phone sized, whatever the test window is
          canShowGrid = false,
        )
      }
    }

  private companion object {
    val PAGES =
      persistentListOf(
        DashboardPage(DashboardPageId("main"), "Main"),
        DashboardPage(DashboardPageId("savings"), "Savings"),
      )

    val WIDGETS: Map<DashboardItem, ChartData> =
      linkedMapOf(
        widget("cash-flow", PREVIEW_CASH_FLOW_META) to PREVIEW_CASH_FLOW_DATA,
        widget("net-worth", PREVIEW_NET_WORTH_META) to PREVIEW_NET_WORTH_DATA,
        widget("age-of-money", AgeOfMoneyReportMeta()) to PREVIEW_AGE_OF_MONEY_DATA,
      )

    fun widget(id: String, meta: ReportMeta) =
      DashboardItem(id = WidgetId(id), x = 0, y = 0, meta = meta)
  }
}

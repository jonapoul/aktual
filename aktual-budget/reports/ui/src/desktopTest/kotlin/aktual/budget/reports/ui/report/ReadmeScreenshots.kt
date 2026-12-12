package aktual.budget.reports.ui.report

import aktual.budget.model.WidgetId
import aktual.budget.reports.components.PREVIEW_CUSTOM_DATA
import aktual.budget.reports.components.PREVIEW_SANKEY_DATA
import aktual.budget.reports.vm.SankeyReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.report.CustomReportState
import aktual.budget.reports.vm.report.ReportState
import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun custom() =
    readmeScreenshot("feature_reports_custom", budgetName = Demo.BUDGET_NAME, colors = DarkColors) {
      // Charts build and animate on a background dispatcher that the test can't wait for, except in
      // inspection mode
      CompositionLocalProvider(LocalInspectionMode provides true) {
        CustomReportScaffold(
          state =
            CustomReportState.Loaded(
              name = PREVIEW_CUSTOM_DATA.title,
              draft = PREVIEW_CUSTOM_DATA.config,
              preview = PREVIEW_CUSTOM_DATA,
              isEditing = false,
              hasChanges = false,
            ),
          onAction = {},
        )
      }
    }

  @Test
  fun sankey() =
    readmeScreenshot("feature_reports_sankey", budgetName = Demo.BUDGET_NAME, colors = DarkColors) {
      ReportScaffold(
        state =
          ReportState.Loaded(
            type = Sankey,
            item =
              DashboardItem(
                id = WidgetId("sankey"),
                x = 0,
                y = 0,
                meta = SankeyReportMeta(name = "Sankey"),
              ),
            data = PREVIEW_SANKEY_DATA,
          ),
        onAction = {},
      )
    }
}

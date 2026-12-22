package aktual.budget.reports.ui.report

import aktual.budget.model.WidgetId
import aktual.budget.reports.components.ChartTags
import aktual.budget.reports.components.JUL_2025
import aktual.budget.reports.components.PREVIEW_BUDGET_ANALYSIS_DATA
import aktual.budget.reports.components.PREVIEW_NET_WORTH_DATA
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.Tags
import aktual.budget.reports.vm.BudgetAnalysisReportMeta
import aktual.budget.reports.vm.NetWorthReportMeta
import aktual.budget.reports.vm.ReportMeta
import aktual.budget.reports.vm.SpendingAverageRange.LastMonths
import aktual.budget.reports.vm.SpendingReportMeta
import aktual.budget.reports.vm.TimeFrame
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.report.ReportState
import aktual.core.ui.Tags as CoreTags
import aktual.test.setPreviewContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.YearMonth

class ReportSettingsPanelTest {
  @Test
  fun `Settings show in a panel beside the chart on wide screens`() = runComposeUiTest {
    // given
    val actions = mutableListOf<Action>()
    setPreviewContent { ReportScaffold(isWide = true, state = STATE, onAction = { actions += it }) }

    // when
    onNodeWithTag(ChartTags.ChartSettings).performClick()

    // then
    onNodeWithText("Net worth settings").assertExists()
    onNodeWithTag(ChartTags.ZoomableChart).assertExists()

    // when
    onNodeWithText("Stacked").performClick()

    // then
    assertThat(actions.edited()).isEqualTo(NetWorthReportMeta(mode = Stacked))
  }

  @Test
  fun `Settings button toggles the panel`() = runComposeUiTest {
    // given
    setPreviewContent { ReportScaffold(isWide = true, state = STATE, onAction = {}) }
    onNodeWithTag(ChartTags.ChartSettings).performClick()
    onNodeWithText("Net worth settings").assertExists()

    // when
    onNodeWithTag(ChartTags.ChartSettings).performClick()

    // then
    onNodeWithText("Net worth settings").assertDoesNotExist()
  }

  @Test
  fun `Close button hides the panel`() = runComposeUiTest {
    // given
    setPreviewContent { ReportScaffold(isWide = true, state = STATE, onAction = {}) }
    onNodeWithTag(ChartTags.ChartSettings).performClick()

    // when
    onNodeWithContentDescription("Close").performClick()

    // then
    onNodeWithText("Net worth settings").assertDoesNotExist()
  }

  @Test
  fun `Back on a panel sub-page goes back to the settings`() = runComposeUiTest {
    // given
    setPreviewContent {
      ReportScaffold(
        isWide = true,
        state = ANALYSIS,
        editorData = PREVIEW_QUERY_DATA,
        onAction = {},
      )
    }
    onNodeWithTag(ChartTags.ChartSettings).performClick()
    onNodeWithTag(Tags.TimeFrameRow).performClick()
    onNodeWithText("Last year").assertExists()

    // when
    back().performClick()

    // then
    onNodeWithText("Last year").assertDoesNotExist()
    onNodeWithText("Chart settings").assertExists()
    back().assertDoesNotExist()
  }

  @Test
  fun `Average spending picks its range instead of a month to compare to`() = runComposeUiTest {
    // given
    var state by mutableStateOf(SPENDING)
    setPreviewContent {
      ReportScaffold(
        isWide = true,
        state = state,
        editorData = PREVIEW_QUERY_DATA,
        onAction = { action ->
          if (action is EditSettings) {
            state = state.copy(draft = action.transform(state.draft))
          }
        },
      )
    }
    onNodeWithTag(ChartTags.ChartSettings).performClick()
    onNodeWithText("Compare to").assertExists()
    onNodeWithText("Average range").assertDoesNotExist()

    // when
    onNodeWithText("Average").performClick()
    onNodeWithText("Average range").performClick()
    onNodeWithText("Last 6 months").performClick()

    // then
    assertThat(state.draft)
      .isEqualTo(SpendingReportMeta(mode = Average, averageRange = LastMonths(6)))
  }

  private fun ComposeUiTest.back() = onNodeWithTag(CoreTags.SheetBack)

  // Applies each edit the scaffold sent to the draft
  private fun List<Action>.edited(): ReportMeta =
    filterIsInstance<Action.EditSettings>().fold(STATE.draft) { meta, edit -> edit.transform(meta) }

  private companion object {
    val STATE =
      ReportState.Loaded(
        type = NetWorth,
        item = DashboardItem(id = WidgetId("test"), x = 0, y = 0, meta = NetWorthReportMeta()),
        data = PREVIEW_NET_WORTH_DATA,
      )

    val SPENDING =
      ReportState.Loaded(
        type = Spending,
        item = DashboardItem(id = WidgetId("spending"), x = 0, y = 0, meta = SpendingReportMeta()),
        data = JUL_2025,
      )

    val ANALYSIS =
      ReportState.Loaded(
        type = BudgetAnalysis,
        item =
          DashboardItem(
            id = WidgetId("analysis"),
            x = 0,
            y = 0,
            meta =
              BudgetAnalysisReportMeta(
                timeFrame = TimeFrame(YearMonth(2025, 1), YearMonth(2025, 6), Static),
              ),
          ),
        data = PREVIEW_BUDGET_ANALYSIS_DATA,
      )
  }
}

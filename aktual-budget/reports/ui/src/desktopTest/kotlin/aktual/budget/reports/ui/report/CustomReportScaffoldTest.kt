package aktual.budget.reports.ui.report

import aktual.budget.reports.components.ChartTags
import aktual.budget.reports.components.PREVIEW_CUSTOM_DATA
import aktual.budget.reports.ui.Tags
import aktual.budget.reports.vm.report.CustomReportState
import aktual.budget.rules.components.ConditionTags
import aktual.test.setPreviewContent
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.collections.immutable.persistentSetOf

class CustomReportScaffoldTest {
  @Test
  fun `Settings open from the toolbar, and close when done`() = runComposeUiTest {
    // given
    setPreviewContent { CustomReportScaffold(state = state(), onAction = {}) }
    onNodeWithTag(ConditionTags.QuerySheetDone).assertDoesNotExist()
    onNodeWithTag(Tags.RevertReport).assertDoesNotExist()

    // when
    onNodeWithTag(ChartTags.ChartSettings).performClick()

    // then
    onNodeWithTag(ConditionTags.QuerySheetDone).assertExists()

    // when
    onNodeWithTag(ConditionTags.QuerySheetDone).performScrollTo().performClick()
    waitForIdle()

    // then
    onNodeWithTag(ConditionTags.QuerySheetDone).assertDoesNotExist()
  }

  @Test
  fun `Revert sends its action`() = runComposeUiTest {
    // given
    val actions = mutableListOf<CustomReportAction>()
    setPreviewContent {
      CustomReportScaffold(
        state = state(hasChanges = true),
        onAction = { actions += it },
      )
    }

    // when
    onNodeWithTag(Tags.RevertReport).performClick()

    // then
    assertThat(actions).containsExactly(ReportEditorAction.Revert)
  }

  @Test
  fun `Saving is offered once there are changes`() = runComposeUiTest {
    // given
    val actions = mutableListOf<CustomReportAction>()
    setPreviewContent {
      CustomReportScaffold(
        state = state(hasChanges = true),
        onAction = { actions += it },
      )
    }

    // when
    onNodeWithTag(Tags.SaveReport).performClick()

    // then
    assertThat(actions).containsExactly(ReportEditorAction.Save)
  }

  @Test
  fun `Saving isn't offered without changes`() = runComposeUiTest {
    setPreviewContent {
      CustomReportScaffold(state = state(), onAction = {})
    }

    onNodeWithTag(Tags.SaveReport).assertDoesNotExist()
  }

  @Test
  fun `New reports can be saved before any changes`() = runComposeUiTest {
    // given
    val actions = mutableListOf<CustomReportAction>()
    setPreviewContent {
      CustomReportScaffold(
        state = state().copy(name = "", isNew = true),
        onAction = { actions += it },
      )
    }

    // when
    onNodeWithText("New custom report").assertExists()
    onNodeWithTag(Tags.SaveReport).performClick()

    // then
    assertThat(actions).containsExactly(ReportEditorAction.Save)
  }

  @Test
  fun `Picking a graph applies its rules`() = runComposeUiTest {
    // given
    val actions = mutableListOf<CustomReportAction>()
    setPreviewContent {
      CustomReportScaffold(state = state(), startWithSettings = true, onAction = { actions += it })
    }

    // when
    onNodeWithText("Graph").performClick()
    onNodeWithText("Area").performClick()

    // then
    val edit = actions.single() as Edit
    val edited = edit.transform(PREVIEW_CUSTOM_DATA.config)
    assertThat(edited.graphType).isEqualTo(AreaGraph)
    assertThat(edited.groupBy).isEqualTo(Interval)
  }

  @Test
  fun `Total mode can't pick a line graph`() = runComposeUiTest {
    // given
    setPreviewContent {
      CustomReportScaffold(state = state(), startWithSettings = true, onAction = {})
    }

    // when
    onNodeWithText("Graph").performClick()

    // then
    onNodeWithText("Line").assertIsNotEnabled()
  }

  @Test
  fun `Switches toggle their option`() = runComposeUiTest {
    // given
    val actions = mutableListOf<CustomReportAction>()
    setPreviewContent {
      CustomReportScaffold(state = state(), startWithSettings = true, onAction = { actions += it })
    }

    // when
    onNodeWithText("Show empty rows").performScrollTo().performClick()

    // then
    val edit = actions.single() as Edit
    assertThat(edit.transform(PREVIEW_CUSTOM_DATA.config).showEmpty).isTrue()
  }

  @Test
  fun `Menu renames the report, but not to a taken name`() = runComposeUiTest {
    // given
    val actions = mutableListOf<CustomReportAction>()
    setPreviewContent {
      CustomReportScaffold(
        state = state(),
        takenNames = persistentSetOf("Taken"),
        onAction = { actions += it },
      )
    }
    onNodeWithTag(Tags.ReportMenu).performClick()
    onNodeWithText("Rename").performClick()

    // when
    onNode(hasSetTextAction()).performTextReplacement("Taken")

    // then
    onNodeWithText("Save").assertIsNotEnabled()

    // when
    onNode(hasSetTextAction()).performTextReplacement("Groceries")
    onNodeWithText("Save").performClick()

    // then
    assertThat(actions).containsExactly(CustomReportAction.Rename("Groceries"))
  }

  private fun state(hasChanges: Boolean = false) =
    CustomReportState.Loaded(
      name = PREVIEW_CUSTOM_DATA.title,
      draft = PREVIEW_CUSTOM_DATA.config,
      preview = PREVIEW_CUSTOM_DATA,
      hasChanges = hasChanges,
    )
}

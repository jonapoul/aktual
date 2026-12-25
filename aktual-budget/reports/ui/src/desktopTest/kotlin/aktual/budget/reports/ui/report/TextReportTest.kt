package aktual.budget.reports.ui.report

import aktual.budget.model.WidgetId
import aktual.budget.reports.components.ChartAction
import aktual.budget.reports.components.ChartTags
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.Tags
import aktual.budget.reports.vm.MarkdownReportMeta
import aktual.budget.reports.vm.TextData
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.report.ReportState
import aktual.test.setPreviewContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test

class TextReportTest {
  private val actions = mutableListOf<Action>()
  private var state by mutableStateOf(state("old"))

  @Test
  fun `Opens in the editor without changes`() = runComposeUiTest {
    // when
    setReport()

    // then
    editor().assertTextEquals("old")
    onNodeWithTag(Tags.SaveReport).assertDoesNotExist()
    assertThat(actions).isEmpty()
  }

  @Test
  fun `Typing and aligning send edits`() = runComposeUiTest {
    // given
    setReport()

    // when
    editor().performTextReplacement("new")
    onNodeWithContentDescription("Align right").performClick()

    // then
    assertThat(actions)
      .containsExactly(
        Action.Chart(ChartAction.SetText("new")),
        Action.Chart(ChartAction.SetTextAlign(Right)),
      )
  }

  @Test
  fun `Late updates don't undo typing`() = runComposeUiTest {
    // given
    setReport()
    editor().performTextReplacement("a")
    waitForIdle()
    editor().performTextReplacement("ab")
    waitForIdle()

    // when the draft catches up one edit at a time
    state = state("a", hasChanges = true)
    waitForIdle()

    // then
    editor().assertTextEquals("ab")

    // when
    state = state("ab", hasChanges = true)
    waitForIdle()

    // then
    editor().assertTextEquals("ab")
  }

  @Test
  fun `Reverting puts the saved text back`() = runComposeUiTest {
    // given
    setReport()
    editor().performTextReplacement("new")
    waitForIdle()
    state = state("new", hasChanges = true)
    waitForIdle()
    actions.clear()

    // when
    onNodeWithTag(Tags.RevertReport).performClick()
    state = state("old")
    waitForIdle()

    // then
    editor().assertTextEquals("old")
    assertThat(actions).containsExactly(Action.RevertSettings)
  }

  @Test
  fun `Preview shows unsaved text`() = runComposeUiTest {
    // given
    setReport()
    editor().performTextInput("new ")

    // when
    onNodeWithText("Preview").performClick()

    // then
    onNodeWithTag(ChartTags.TextEditor).assertDoesNotExist()
    waitUntilExactlyOneExists(hasText("new", substring = true))
  }

  private fun ComposeUiTest.editor() = onNodeWithTag(ChartTags.TextEditor)

  private fun ComposeUiTest.setReport() = setPreviewContent {
    ReportScaffold(isWide = false, state = state, onAction = { actions += it })
  }

  private fun state(content: String, hasChanges: Boolean = false) =
    ReportState.Loaded(
      type = Markdown,
      item = DashboardItem(id = WidgetId("text"), x = 0, y = 0, meta = MarkdownReportMeta("old")),
      data = TextData(content),
      draft = MarkdownReportMeta(content),
      hasChanges = hasChanges,
    )
}

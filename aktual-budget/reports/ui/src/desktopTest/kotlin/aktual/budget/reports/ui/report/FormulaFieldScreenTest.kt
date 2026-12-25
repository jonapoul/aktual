package aktual.budget.reports.ui.report

import aktual.budget.formula.ErrorValue
import aktual.budget.reports.components.PREVIEW_FORMULA_DATA
import aktual.budget.reports.ui.Tags
import aktual.budget.reports.vm.FormulaData
import aktual.budget.reports.vm.FormulaOutput
import aktual.test.setPreviewContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class FormulaFieldScreenTest {
  private val changes = mutableListOf<String>()
  private val openedUrls = mutableListOf<String>()
  private var closed = false

  @Test
  fun `Typing sends each change and Done keeps it`() = runComposeUiTest {
    // given
    setScreen()

    // when
    onNodeWithTag(Tags.FormulaField).performTextReplacement("=1 + 1")
    onNodeWithTag(Tags.FormulaDone).performClick()

    // then
    waitForIdle()
    assertThat(changes.last()).isEqualTo("=1 + 1")
    assertThat(closed).isTrue()
  }

  @Test
  fun `Back puts the original text back`() = runComposeUiTest {
    // given
    setScreen()
    onNodeWithTag(Tags.FormulaField).performTextReplacement("=1 + 1")
    waitForIdle()

    // when
    onNodeWithContentDescription("Navigate back").performClick()

    // then
    assertThat(changes.last()).isEqualTo(INITIAL)
    assertThat(closed).isTrue()
  }

  @Test
  fun `Errors replace the result`() = runComposeUiTest {
    // when
    setScreen(
      PREVIEW_FORMULA_DATA.copy(
        output = FormulaOutput.Failure(ErrorValue(Generic, UnexpectedEnd, null)),
      ),
    )

    // then
    onNodeWithTag(Tags.FormulaResult).assertDoesNotExist()
    onNodeWithText("#ERROR!\nThe formula ends too soon").assertExists()
  }

  @Test
  fun `Shortcuts insert at the cursor`() = runComposeUiTest {
    // given
    setScreen()
    onNodeWithTag(Tags.FormulaField).performTextReplacement("=")

    // when
    onNodeWithText("SUM()").performScrollTo().performClick()
    onNodeWithText("\"groceries\"").performScrollTo().performClick()

    // then
    waitForIdle()
    assertThat(changes.last()).isEqualTo("=SUM(\"groceries\")")
  }

  @Test
  fun `Searching all functions inserts the picked one`() = runComposeUiTest {
    // given
    setScreen()
    onNodeWithTag(Tags.FormulaField).performTextReplacement("=")
    onNodeWithTag(Tags.AllFunctions).performScrollTo().performClick()

    // when
    onNodeWithTag(Tags.FunctionSearch).performTextReplacement("yearf")

    // then
    onNodeWithText("YEAR()").assertDoesNotExist()

    // when
    onNodeWithText("YEARFRAC()").performClick()
    waitForIdle()
    onNodeWithText("\"groceries\"").performScrollTo().performClick()

    // then
    waitForIdle()
    onNodeWithTag(Tags.FunctionSearch).assertDoesNotExist()
    assertThat(changes.last()).isEqualTo("=YEARFRAC(\"groceries\")")
  }

  @Test
  fun `Searching for an unknown function finds nothing`() = runComposeUiTest {
    // given
    setScreen()
    onNodeWithTag(Tags.AllFunctions).performScrollTo().performClick()

    // when
    onNodeWithTag(Tags.FunctionSearch).performTextReplacement("nope")

    // then
    onNodeWithText("No results").assertExists()
  }

  @Test
  fun `Docs open at the function reference and stay on the screen`() = runComposeUiTest {
    // given
    setScreen()

    // when
    onNodeWithTag(Tags.FormulaDocs).performClick()

    // then
    assertThat(openedUrls)
      .containsExactly("https://actualbudget.org/docs/experimental/formulas#function-reference")
    assertThat(closed).isFalse()
  }

  private fun ComposeUiTest.setScreen(preview: FormulaData = PREVIEW_FORMULA_DATA) =
    setPreviewContent {
      val uriHandler =
        object : UriHandler {
          override fun openUri(uri: String) {
            openedUrls += uri
          }
        }
      CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        FormulaFieldScreen(
          field = Formula,
          initialText = INITIAL,
          preview = preview,
          queryNames = persistentListOf("groceries"),
          onChange = { changes += it },
          onClose = { closed = true },
        )
      }
    }

  private companion object {
    const val INITIAL = "=SUM(1, 2)"
  }
}

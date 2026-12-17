package aktual.core.ui

import aktual.test.setPreviewContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class ConfirmSheetTest {
  private val events = mutableListOf<String>()
  private var isShowing by mutableStateOf(true)

  @Test
  fun `Confirming runs the action and closes the sheet`() = runSheetTest {
    click("Delete")

    onNodeWithText("Delete it?").assertDoesNotExist()
    assertThat(events).containsExactly("confirm", "dismiss")
  }

  @Test
  fun `Cancelling only closes the sheet`() = runSheetTest {
    click("Cancel")

    onNodeWithText("Delete it?").assertDoesNotExist()
    assertThat(events).containsExactly("dismiss")
  }

  private fun runSheetTest(action: suspend ComposeUiTest.() -> Unit) = runComposeUiTest {
    setPreviewContent {
      if (isShowing) {
        ConfirmSheet(
          title = "Delete it?",
          message = "It can't be restored",
          confirmText = "Delete",
          onConfirm = { events += "confirm" },
          onDismiss = {
            events += "dismiss"
            isShowing = false
          },
        )
      }
    }
    onNodeWithText("It can't be restored").assertExists()
    action()
  }

  private fun ComposeUiTest.click(text: String) {
    onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
  }
}

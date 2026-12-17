package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.test.setPreviewContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class SwipeToRevealTest {
  private val events = mutableListOf<String>()

  @Test
  fun `Right-clicking opens a menu of the actions without clicking the row`() = runSwipeTest {
    menuItem("Rename").assertDoesNotExist()

    onNodeWithTag(ROW).performMouseInput { rightClick() }
    waitForIdle()

    menuItem("Rename").assertExists()
    menuItem("Delete").assertExists()
    assertThat(events).isEmpty()
  }

  @Test
  fun `Choosing a menu item runs it and closes the menu`() = runSwipeTest {
    onNodeWithTag(ROW).performMouseInput { rightClick() }
    waitForIdle()

    menuItem("Delete").performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()

    menuItem("Delete").assertDoesNotExist()
    assertThat(events).containsExactly("delete")
  }

  @Test
  fun `Screen readers get the actions`() = runSwipeTest {
    val actions =
      onNodeWithTag(ITEM)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsActions.CustomActions)
        .orEmpty()

    assertThat(actions.map { it.label }).containsExactly("Rename", "Delete")
    assertThat(actions.last().action()).isEqualTo(true)
    assertThat(events).containsExactly("delete")
  }

  // The same labels are on the buttons behind the row
  private fun ComposeUiTest.menuItem(text: String): SemanticsNodeInteraction =
    onNode(hasText(text) and hasAnyAncestor(isPopup()))

  private fun runSwipeTest(action: suspend ComposeUiTest.() -> Unit) = runComposeUiTest {
    setPreviewContent {
      SwipeToReveal(
        modifier = Modifier.testTag(ITEM),
        actions =
          persistentListOf(
            SwipeAction("Rename", AktualIcons.Pencil1, Gray, White) {
              events += "rename"
            },
            SwipeAction("Delete", AktualIcons.Trash, Red, White, true) {
              events += "delete"
            },
          ),
        isOpen = false,
        onOpenChange = {},
      ) {
        Box(
          Modifier.testTag(ROW).fillMaxWidth().height(64.dp).clickable { events += "row" },
        )
      }
    }
    action()
  }

  private companion object {
    const val ITEM = "item"
    const val ROW = "row"
  }
}

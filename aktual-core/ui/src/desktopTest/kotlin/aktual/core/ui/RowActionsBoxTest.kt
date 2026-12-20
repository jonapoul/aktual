package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.model.RowActions
import aktual.test.setPreviewContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class RowActionsBoxTest {
  private val events = mutableListOf<String>()

  @Test
  fun `Right-clicking opens a menu of the actions without clicking the row`() =
    runRowTest(Swipe) {
      menuItem("Rename").assertDoesNotExist()

      onNodeWithTag(ROW).performMouseInput { rightClick() }
      waitForIdle()

      menuItem("Rename").assertExists()
      menuItem("Delete").assertExists()
      assertThat(events).isEmpty()
    }

  @Test
  fun `Choosing a menu item runs it and closes the menu`() =
    runRowTest(Swipe) {
      onNodeWithTag(ROW).performMouseInput { rightClick() }
      waitForIdle()

      menuItem("Delete").performSemanticsAction(SemanticsActions.OnClick)
      waitForIdle()

      menuItem("Delete").assertDoesNotExist()
      assertThat(events).containsExactly("delete")
    }

  @Test
  fun `Screen readers get the actions`() =
    runRowTest(Swipe) {
      val actions =
        onNodeWithTag(ITEM)
          .fetchSemanticsNode()
          .config
          .getOrNull(SemanticsActions.CustomActions)
          .orEmpty()

      assertThat(actions)
        .extracting(CustomAccessibilityAction::label)
        .containsExactly("Rename", "Delete")
      assertThat(actions.last().action()).isEqualTo(true)
      assertThat(events).containsExactly("delete")
    }

  @Test
  fun `Menu mode opens the actions from a button`() =
    runRowTest(Menu) {
      onNodeWithContentDescription("Row options").performSemanticsAction(SemanticsActions.OnClick)
      waitForIdle()

      menuItem("Rename").assertExists()
      menuItem("Delete").performSemanticsAction(SemanticsActions.OnClick)
      waitForIdle()

      menuItem("Delete").assertDoesNotExist()
      assertThat(events).containsExactly("delete")
    }

  @Test
  fun `Menu mode can't be swiped`() =
    runRowTest(Menu) {
      onNodeWithTag(ROW).performTouchInput { swipeLeft() }
      waitForIdle()

      onNodeWithText("Delete").assertDoesNotExist()
      assertThat(events).doesNotContain("open")
    }

  @Test
  fun `Swipe mode opens by swiping and has no button`() =
    runRowTest(Swipe) {
      onNodeWithContentDescription("Row options").assertDoesNotExist()

      onNodeWithTag(ROW).performTouchInput { swipeLeft() }
      waitForIdle()

      assertThat(events).contains("open")
    }

  @Test
  fun `Long-pressing opens the menu without clicking the row`() =
    runRowTest(Menu, openOnLongPress = true) {
      onNodeWithTag(ROW).performTouchInput { longClick() }
      waitForIdle()

      menuItem("Delete").assertExists()
      assertThat(events).isEmpty()
    }

  @Test
  fun `Tapping still clicks a row that opens on long-press`() =
    runRowTest(Menu, openOnLongPress = true) {
      onNodeWithTag(ROW).performTouchInput { click() }
      waitForIdle()

      menuItem("Delete").assertDoesNotExist()
      assertThat(events).containsExactly("row")
    }

  // The same labels are on the buttons behind the row
  private fun ComposeUiTest.menuItem(text: String): SemanticsNodeInteraction =
    onNode(hasText(text) and hasAnyAncestor(isPopup()))

  private fun runRowTest(
    mode: RowActions,
    openOnLongPress: Boolean = false,
    action: suspend ComposeUiTest.() -> Unit,
  ) = runComposeUiTest {
    setPreviewContent {
      CompositionLocalProvider(LocalRowActions provides mode) {
        RowActionsBox(
          name = "Row",
          modifier = Modifier.testTag(ITEM),
          actions =
            persistentListOf(
              RowAction("Rename", AktualIcons.Pencil1, Gray, White) {
                events += "rename"
              },
              RowAction("Delete", AktualIcons.Trash, Red, White, true) {
                events += "delete"
              },
            ),
          isOpen = false,
          onOpenChange = { isOpen -> if (isOpen) events += "open" },
          openOnLongPress = openOnLongPress,
        ) { menuButton ->
          Box(
            Modifier.testTag(ROW).fillMaxWidth().height(64.dp).clickable { events += "row" },
          ) {
            menuButton()
          }
        }
      }
    }
    action()
  }

  private companion object {
    const val ITEM = "item"
    const val ROW = "row"
  }
}

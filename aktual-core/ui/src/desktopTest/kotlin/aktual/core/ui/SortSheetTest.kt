package aktual.core.ui

import aktual.budget.model.SortDirection
import aktual.test.setPreviewContent
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThan
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class SortSheetTest {
  private var changed: Pair<String, SortDirection>? = null

  @Test
  fun `Directions are ascending then descending by default`() = runComposeUiTest {
    setPreviewContent {
      SortSheetContent(FIELDS, "Date", Descending, { it }, { f, d -> changed = f to d })
    }

    onNodeWithText("Descending").assertIsSelected()
    assertAbove("Ascending", "Descending")
  }

  @Test
  fun `Directions use the given order and labels`() = runComposeUiTest {
    // given
    setPreviewContent {
      SortSheetContent(
        fields = FIELDS,
        field = "Date",
        direction = Descending,
        fieldLabel = { it },
        onChange = { field, direction -> changed = field to direction },
        directions = persistentListOf(SortDirection.Descending, SortDirection.Ascending),
        directionLabel = { if (it == Descending) "Newest first" else "Oldest first" },
      )
    }
    onNodeWithText("Newest first").assertIsSelected()
    assertAbove("Newest first", "Oldest first")
    onNodeWithText("Descending").assertDoesNotExist()

    // when
    onNodeWithText("Oldest first").performClick()

    // then
    assertThat(changed).isEqualTo("Date" to SortDirection.Ascending)
  }

  private fun ComposeUiTest.assertAbove(first: String, second: String) =
    assertThat(onNodeWithText(first).getBoundsInRoot().top)
      .isLessThan(onNodeWithText(second).getBoundsInRoot().top)

  private companion object {
    val FIELDS = persistentListOf("Name", "Date")
  }
}

package aktual.budget.transactions.ui

import aktual.budget.transactions.vm.LoadedAccount
import aktual.core.ui.rememberHazedTopBarState
import aktual.test.setPreviewContent
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class TransactionsMenuTest {
  @Test
  fun `An open account can be closed but not reopened or deleted`() =
    runMenuTest(false) { actions ->
      onNodeWithText("Reopen account").assertDoesNotExist()
      onNodeWithText("Delete account").assertDoesNotExist()

      onNodeWithText("Close account").performClick()
      waitForIdle()

      assertThat(actions).containsExactly(Action.CloseAccount(PREVIEW_ACCOUNT.id))
    }

  @Test
  fun `A closed account can be reopened or deleted but not closed`() =
    runMenuTest(true) { actions ->
      onNodeWithText("Close account").assertDoesNotExist()
      onNodeWithText("Delete account").assertExists()

      onNodeWithText("Reopen account").performClick()
      waitForIdle()

      assertThat(actions).containsExactly(Action.ReopenAccount)
    }

  private fun runMenuTest(
    closed: Boolean,
    test: ComposeUiTest.(actions: List<Action>) -> Unit,
  ) = runComposeUiTest {
    val actions = mutableListOf<Action>()
    setPreviewContent {
      TransactionsTitleBar(
        hazeState = rememberHazedTopBarState(),
        listState = rememberLazyListState(),
        loadedAccount = LoadedAccount.SpecificAccount(PREVIEW_ACCOUNT.copy(closed = closed)),
        onAction = { actions += it },
        onOpenViewOptions = {},
      )
    }
    onNodeWithContentDescription("Menu").performClick()
    waitForIdle()
    test(actions)
  }
}

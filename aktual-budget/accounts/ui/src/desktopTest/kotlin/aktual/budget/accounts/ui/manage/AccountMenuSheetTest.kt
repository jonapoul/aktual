package aktual.budget.accounts.ui.manage

import aktual.budget.accounts.vm.manage.ManagedAccount
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.core.ui.HostedSheet
import aktual.core.ui.Tags
import aktual.test.setPreviewContent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test

class AccountMenuSheetTest {
  private val actions = mutableListOf<ManageAccountsAction>()
  private val events = mutableListOf<String>()
  private var isShowing by mutableStateOf(true)
  private var isLoading by mutableStateOf(false)

  @Test
  fun `Editing opens a page of the same sheet, and back returns to the menu`() = runMenuTest {
    // given
    back().assertDoesNotExist()

    // when
    click(EDIT_ITEM)

    // then
    onNodeWithText("Edit page").assertExists()
    onNodeWithText(EDIT_ITEM).assertDoesNotExist()

    // when
    back().performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()

    // then
    onNodeWithText(EDIT_ITEM).assertExists()
    back().assertDoesNotExist()
    assertThat(events).isEmpty()
    assertThat(actions).isEmpty()
  }

  @Test
  fun `The menu stays until a page has loaded`() = runMenuTest {
    // given
    isLoading = true

    // when
    click(CLOSE_ITEM)

    // then
    onNodeWithText(CLOSE_ITEM).assertExists()
    back().assertDoesNotExist()

    // when
    isLoading = false
    waitForIdle()

    // then
    onNodeWithText("Close page").assertExists()
    onNodeWithText(CLOSE_ITEM).assertDoesNotExist()
    back().assertExists()
  }

  @Test
  fun `Finishing on a page closes the whole sheet`() = runMenuTest {
    // given
    click(EDIT_ITEM)

    // when
    click("Finish")

    // then
    onNodeWithText("Edit page").assertDoesNotExist()
    onNodeWithText(EDIT_ITEM).assertDoesNotExist()
    assertThat(events).containsExactly("finished", "sheet dismissed")
  }

  @Test
  fun `Viewing transactions closes the sheet`() = runMenuTest {
    // when
    click("View transactions")

    // then
    onNodeWithText(EDIT_ITEM).assertDoesNotExist()
    assertThat(actions).containsExactly(ViewTransactions(ACCOUNT.id))
    assertThat(events).containsExactly("sheet dismissed")
  }

  private fun runMenuTest(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
    setPreviewContent {
      if (isShowing) {
        AccountMenuSheet(
          account = ACCOUNT,
          groupName = null,
          onDismiss = {
            events += "sheet dismissed"
            isShowing = false
          },
          onAction = { actions += it },
        ) { page, onBack, menu ->
          if (isLoading) {
            menu()
          } else {
            HostedSheet(onDismiss = onBack) {
              Text("$page page")
              TextButton(onClick = { dismiss { events += "finished" } }) { Text("Finish") }
            }
          }
        }
      }
    }
    onNodeWithText(EDIT_ITEM).assertExists()
    test()
  }

  // A pointer click doesn't reach the sheet's buttons in desktop tests
  private fun ComposeUiTest.click(text: String) {
    onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
  }

  private fun ComposeUiTest.back() = onNodeWithTag(Tags.SheetBack)

  private companion object {
    const val EDIT_ITEM = "Edit name, notes and group"
    const val CLOSE_ITEM = "Close account"

    val ACCOUNT =
      ManagedAccount(
        id = AccountId("current"),
        name = "Current account",
        balance = Amount(120.50),
        transactionCount = 12,
        hasNotes = false,
        offBudget = false,
        group = null,
      )
  }
}

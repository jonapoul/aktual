package aktual.budget.transactions.ui

import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsDensity
import aktual.test.setPreviewContent
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test
import kotlinx.collections.immutable.toImmutableList

class TransactionsTopBarTest {
  @Test
  fun `Clicking the balance strip doesn't open the transaction underneath`() =
    clickHeader(Comfortable, header = "Balance")

  @Test
  fun `Clicking a column header only sorts and doesn't open the transaction underneath`() =
    clickHeader(Dense, header = "Payee", Action.SetSort(TransactionSort(Payee, Ascending)))

  @Test
  fun `Clicking the year doesn't open the transaction underneath`() =
    clickHeader(Comfortable, header = "2025")

  private fun clickHeader(
    density: TransactionsDensity,
    header: String,
    vararg expected: Action,
  ) = runComposeUiTest {
    // given
    val actions = mutableListOf<Action>()
    val transactions =
      List(size = 50) { TRANSACTION_1.copy(id = TransactionId("id-$it")) }.toImmutableList()
    setPreviewContent {
      TransactionsScaffold(
        pagingData = previewPagingData(transactions),
        loadedAccount = AllAccounts,
        density = density,
        balance = PREVIEW_BALANCE,
        onAction = { actions += it },
      )
    }
    waitUntil { onAllNodesWithText("Nando's").fetchSemanticsNodes().isNotEmpty() }

    // when
    onNode(hasScrollToIndexAction()).performScrollToIndex(index = 20)
    onNodeWithText(header).performClick()
    waitForIdle()

    // then
    assertThat(actions).containsExactly(*expected)
  }
}

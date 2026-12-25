package aktual.budget.transactions.ui

import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionsDensity
import aktual.budget.transactions.domain.TransactionSection
import aktual.budget.transactions.domain.TransactionSection.Named
import aktual.budget.transactions.vm.RowSection
import aktual.budget.transactions.vm.Transaction
import aktual.test.setPreviewContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

class TransactionSortTest {
  private val actions = mutableListOf<Action>()
  private var sort by mutableStateOf(TransactionSort.Default)

  @Test
  fun `A phone picks the order in a sheet`() =
    runSkikoComposeUiTest(size = Size(width = 400f, height = 1200f)) {
      pickPayeeThenDescending(sheetTitles = 1)
    }

  @Test
  fun `Wider windows pick the order in a menu`() =
    runSkikoComposeUiTest(size = Size(width = 700f, height = 1200f)) {
      pickPayeeThenDescending(sheetTitles = 0)
    }

  // A newly picked field starts in its own direction
  private fun ComposeUiTest.pickPayeeThenDescending(sheetTitles: Int) {
    // given
    setScaffold(PREVIEW_TRANSACTIONS)
    onNodeWithText("2025").assertExists()

    // when
    onNodeWithText("Newest first").performClick()
    waitForIdle()
    onNodeWithText("Oldest first").assertExists()
    onAllNodesWithText("Sort by").assertCountEquals(sheetTitles)
    pick("Payee")

    // then
    onNodeWithText("A to Z").assertIsSelected()
    onNodeWithText("Payee, A to Z").assertExists()

    // when
    pick("Z to A")

    // then
    assertThat(actions)
      .containsExactly(
        Action.SetSort(TransactionSort(Payee, Ascending)),
        Action.SetSort(TransactionSort(Payee, Descending)),
      )
  }

  @Test
  fun `Picking a column sorts by it then turns it around`() =
    runSkikoComposeUiTest(size = Size(width = 700f, height = 1200f)) {
      // given
      setScaffold(PREVIEW_TRANSACTIONS, density = Dense)

      // when
      onNodeWithText("Payee").performClick()
      onNodeWithText("Payee").performClick()
      onNodeWithText("Date").performClick()

      // then
      assertThat(actions)
        .containsExactly(
          Action.SetSort(TransactionSort(Payee, Ascending)),
          Action.SetSort(TransactionSort(Payee, Descending)),
          Action.SetSort(TransactionSort(Date, Descending)),
        )
    }

  @Test
  fun `Columns can't be picked on a phone`() =
    runSkikoComposeUiTest(size = Size(width = 400f, height = 1200f)) {
      setScaffold(PREVIEW_TRANSACTIONS, density = Dense)
      onNodeWithText("Payee").assertHasNoClickAction()
    }

  @Test
  fun `Sections after the first have a header`() = runComposeUiTest {
    sort = TransactionSort(Category)
    setScaffold(BY_CATEGORY)

    // Only pinned in the bar
    onAllNodesWithText("Food").assertCountEquals(1)
    onNodeWithText("No category").assertExists()
    onNodeWithText("1 transaction").assertExists()
  }

  @Test
  fun `Payees have no headers`() = runComposeUiTest {
    sort = TransactionSort(Payee)
    setScaffold(
      persistentListOf(
        TRANSACTION_1.inSection(Named("Nando's"), count = 1),
        TRANSACTION_2.inSection(Named("Boots"), count = 1),
      ),
    )

    onAllNodesWithText("Nando's").assertCountEquals(2)
    onAllNodesWithText("Boots").assertCountEquals(1)
  }

  @Test
  fun `Rows out of date order have their full date`() = runComposeUiTest {
    // given
    setScaffold(BY_CATEGORY, density = Dense)
    onAllNodesWithText("06/09").assertCountEquals(2)

    // when
    sort = TransactionSort(Category)
    waitForIdle()

    // then
    onAllNodesWithText("06/09/25").assertCountEquals(2)
    onNodeWithText("Balance").assertExists()
  }

  @Test
  fun `Changing the order goes back to the top`() = runComposeUiTest {
    // given
    val rows = List(100) { TRANSACTION_1.copy(id = TransactionId("$it"), payee = "P$it") }
    setScaffold(rows.toImmutableList())
    onNodeWithText("P0").assertExists()
    onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollToIndex) {
      it(60)
    }
    waitForIdle()
    onNodeWithText("P0").assertDoesNotExist()

    // when
    onNodeWithText("Newest first").performClick()
    waitForIdle()
    pick("Oldest first")

    // then
    onNodeWithText("P0").assertExists()
  }

  private fun ComposeUiTest.pick(option: String) {
    onNodeWithText(option).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
  }

  private fun ComposeUiTest.setScaffold(
    transactions: ImmutableList<Transaction>,
    density: TransactionsDensity = Comfortable,
  ) {
    val pagingData = previewPagingData(transactions)
    setPreviewContent {
      TransactionsScaffold(
        pagingData = pagingData,
        loadedAccount = AllAccounts,
        density = density,
        balance = PREVIEW_BALANCE,
        showRunningBalance = sort.field == Date,
        sort = sort,
        onAction = { action ->
          actions += action
          if (action is SetSort) sort = action.sort
        },
      )
    }
    waitUntil(timeoutMillis = 5_000L) {
      onAllNodesWithText(transactions.first().payee.orEmpty()).fetchSemanticsNodes().isNotEmpty()
    }
  }

  private companion object {
    val BY_CATEGORY =
      persistentListOf(
        TRANSACTION_1.copy(notes = null).inSection(Named("Food"), count = 2),
        TRANSACTION_2.copy(notes = null, category = "Food").inSection(Named("Food"), count = 2),
        TRANSACTION_UNCATEGORISED.inSection(Named(null), count = 1),
      )

    fun Transaction.inSection(section: TransactionSection, count: Int) =
      copy(balance = null, section = RowSection(section, count, Amount(-25.49)))
  }
}

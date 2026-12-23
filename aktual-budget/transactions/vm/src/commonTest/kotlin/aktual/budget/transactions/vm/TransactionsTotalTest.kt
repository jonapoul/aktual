package aktual.budget.transactions.vm

import aktual.budget.model.AccountId
import aktual.budget.model.AccountSpec.AllAccounts
import aktual.budget.model.AccountSpec.SpecificAccount
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.CategorySpec
import aktual.budget.model.Condition
import aktual.budget.model.FilteredSpec
import aktual.budget.model.TagId
import aktual.budget.model.TagSpec
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionsSpec
import aktual.budget.transactions.vm.test.DATE_1
import aktual.budget.transactions.vm.test.DATE_2
import aktual.budget.transactions.vm.test.insertTransaction
import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import kotlin.test.Test
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.JsonPrimitive

internal class TransactionsTotalTest : TransactionsViewModelTestBase() {
  @Test
  fun `Tag list totals its transactions and follows changes`() = runTest {
    // given
    buildViewModel(AllAccounts)
    tags.insert(id = TagId("food"), tag = "food", color = null, description = null)
    with(transactions) {
      insertTransaction("a", "a", "a", "a", notes = "#food", amount = -10.0)
      insertTransaction("b", "b", "b", "b", notes = "#food", amount = 2.5)
      insertTransaction("c", "c", "c", "c", notes = "#foodie", amount = -99.0)
    }

    totalOf(FOOD) {
      awaitTotal(-7.5)

      // when
      transactions.insertTransaction("d", "a", "a", "a", notes = "#food", amount = -1.0)

      // then
      awaitTotal(-8.5)
    }
  }

  @Test
  fun `Splits count their matching parts, or all of them if only the parent matches`() = runTest {
    // given
    buildViewModel(AllAccounts)
    tags.insert(id = TagId("food"), tag = "food", color = null, description = null)
    with(transactions) {
      insertTransaction("p", "a", null, "a", amount = 100.0, isParent = true)
      insertTransaction("p1", "a", "a", "a", notes = "#food", amount = 60.0, parent = "p")
      insertTransaction("p2", "a", "a", "a", amount = 40.0, parent = "p")
      insertTransaction("q", "a", null, "a", notes = "#food", amount = 7.0, isParent = true)
      insertTransaction("q1", "a", "a", "a", amount = 5.0, parent = "q")
      insertTransaction("q2", "a", "a", "a", amount = 2.0, parent = "q")
    }

    // then
    totalOf(FOOD) { awaitTotal(67.0) }
  }

  // Ported from upstream's
  // packages/loot-core/src/server/transactions/split-parent-note-filter.test.ts
  // (actualbudget/actual#9836)
  @Test
  fun `Split children count when only their parent's notes match`() = runTest {
    // given
    buildViewModel(AllAccounts)
    tags.insert(id = TagId("food"), tag = "food", color = null, description = null)
    with(transactions) {
      insertTransaction("n", "a", "a", "a", notes = "#food", amount = -50.0)
      insertTransaction("p", "a", null, "a", notes = "#food", amount = -333.33, isParent = true)
      insertTransaction("p1", "a", "a", "a", notes = "#food", amount = -222.22, parent = "p")
      insertTransaction("p2", "a", "a", "a", amount = -111.11, parent = "p")
      insertTransaction("q", "a", null, "a", notes = "kro", amount = -140.73, isParent = true)
      insertTransaction("q1", "a", "a", "a", notes = "mine", amount = -40.73, parent = "q")
      insertTransaction("q2", "a", "a", "a", amount = -100.0, parent = "q")
    }

    // then
    totalOf(FOOD) { awaitTotal(-383.33) }

    totalOf(TransactionsSpec(SpecificAccount(AccountId("a")))) { account ->
      account.addCondition(Condition(Notes, Contains, JsonPrimitive("#food")))
      awaitTotal(-383.33)

      account.editCondition(index = 0, Condition(Notes, Contains, JsonPrimitive("kro")))
      awaitTotal(-140.73)

      account.addCondition(Condition(Notes, DoesNotContain, JsonPrimitive("mine")))
      // The parent has no "mine" itself, but only the matching child counts
      awaitTotal(-100.0)
    }
  }

  @Test
  fun `A split part listed with its parent isn't counted twice`() = runTest {
    // given
    buildViewModel(AllAccounts)
    with(transactions) {
      insertTransaction("p", "a", null, "a", amount = 100.0, isParent = true)
      insertTransaction("p1", "a", "a", "a", amount = 60.0, parent = "p")
      insertTransaction("p2", "a", "a", "a", amount = 40.0, parent = "p")
      insertTransaction("a", "a", "a", "a", amount = 1.0)
    }
    val ids = listOf("p", "p1", "a").map(::TransactionId)

    // then
    totalOf(TransactionsSpec(filtered = FilteredSpec.SpecificIds("Synced", ids))) {
      awaitTotal(101.0)
    }
  }

  @Test
  fun `Category lists total their transactions`() = runTest {
    // given
    buildViewModel(AllAccounts)
    with(transactions) {
      insertTransaction("a", "a", "a", "a", amount = -10.0)
      insertTransaction("b", "a", "a", "a", amount = -20.0, date = LocalDate(2025, 7, 1))
      insertTransaction("c", "a", null, "a", amount = -3.0)
    }
    val june = CategorySpec.SpecificCategory(CategoryId("a"), YearMonth(2025, 6))

    // then
    totalOf(TransactionsSpec(categorySpec = june)) { awaitTotal(-10.0) }
    totalOf(TransactionsSpec(categorySpec = Uncategorised)) { awaitTotal(-3.0) }
  }

  @Test
  fun `Searching an account shows a total until it's cleared`() = runTest {
    // given
    buildViewModel(AllAccounts)
    with(transactions) {
      insertTransaction("a", "a", "a", "a", amount = -10.0, date = DATE_2)
      insertTransaction("b", "a", "a", "b", amount = -5.0, date = DATE_1)
      insertTransaction("c", "b", "a", "a", amount = -1.0, date = DATE_1)
    }

    totalOf(TransactionsSpec(SpecificAccount(AccountId("a")))) { account ->
      advanceUntilIdle()
      expectNoEvents()

      // when
      account.setQuery("argos")

      // then
      awaitTotal(-10.0)

      // when
      account.clearFilters()

      // then
      awaitTotal(null)
    }
  }

  // Skips the null each list starts with
  private suspend fun totalOf(
    spec: TransactionsSpec,
    validate: suspend ReceiveTurbine<Amount?>.(TransactionsViewModel) -> Unit,
  ) {
    val list = factory.create(spec)
    list.total.test {
      awaitTotal(null)
      validate(list)
      cancelAndIgnoreRemainingEvents()
    }
    list.viewModelScope.cancel()
  }

  // Each write can emit more than once, so this waits for the total to settle on the expected one
  private suspend fun ReceiveTurbine<Amount?>.awaitTotal(expected: Double?) {
    val amount = expected?.let(::Amount)
    do {
      val item = awaitItem()
    } while (item != amount)
  }

  private companion object {
    val FOOD = TransactionsSpec(tagSpec = TagSpec.SpecificTag(TagId("food")))
  }
}

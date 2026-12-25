package aktual.budget.transactions.vm

import aktual.budget.model.AccountId
import aktual.budget.model.AccountSpec
import aktual.budget.model.AccountSpec.AllAccounts
import aktual.budget.model.AccountSpec.SpecificAccount
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.CategorySpec
import aktual.budget.model.FilteredSpec
import aktual.budget.model.TagId
import aktual.budget.model.TagSpec
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSearch
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionSort.Field
import aktual.budget.model.TransactionsSpec
import aktual.budget.model.localChange
import aktual.budget.transactions.domain.TransactionMatcherImpl
import aktual.budget.transactions.domain.TransactionSection.Named
import aktual.budget.transactions.vm.test.DATE_1
import aktual.budget.transactions.vm.test.DATE_2
import aktual.budget.transactions.vm.test.DATE_3
import aktual.budget.transactions.vm.test.asPage
import aktual.budget.transactions.vm.test.insertTransaction
import aktual.budget.transactions.vm.test.pagedDownAndUp
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingSource
import androidx.paging.PagingSource.LoadParams
import androidx.paging.testing.asSnapshot
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.each
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class TransactionsSortTest : TransactionsViewModelTestBase() {
  @Test
  fun `Oldest first is newest first reversed with the same balances`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()
    val specs =
      mapOf(
        "all" to TransactionsSpec(AllAccounts),
        "account" to TransactionsSpec(SpecificAccount(AccountId("c"))),
        "group" to TransactionsSpec(AccountSpec.Group(OnBudget)),
      )

    specs.forEach { [name, spec] ->
      listOf(false, true).forEach { hideReconciled ->
        // when
        val newest = pagingSource(spec, hideReconciled = hideReconciled).whole()
        val source = pagingSource(spec, OLDEST_FIRST, hideReconciled)
        val [down, up] = source.pagedDownAndUp(pageSize = 2)

        // then
        assertThat(source.whole(), name).isEqualTo(newest.reversed())
        assertThat(down, name).isEqualTo(newest.reversed())
        assertThat(up, name).isEqualTo(newest.reversed())
      }
    }
  }

  @Test
  fun `Hidden reconciled rows still count towards oldest first balances`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()
    val spec = TransactionsSpec(SpecificAccount(AccountId("c")))

    // when
    val rows = pagingSource(spec, OLDEST_FIRST, hideReconciled = true).whole()

    // then
    assertThat(rows.map { it.id.toString() to it.balance })
      .containsExactly("t2" to Amount(20.0), "t5" to Amount(18.0), "p" to Amount(118.0))
  }

  @Test
  fun `Other fields page through sections without balances`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()
    val source = pagingSource(TransactionsSpec(AllAccounts), TransactionSort(Payee))

    // when
    val rows = source.whole()
    val [down, up] = source.pagedDownAndUp(pageSize = 2)

    // then
    assertThat(rows.map { it.id.toString() })
      .containsExactly("t4", "t1", "t6", "p", "t5", "t3", "t2")
    assertThat(rows.map { it.section }.distinct())
      .containsExactly(
        RowSection(Named("Argos"), count = 2, total = Amount(17.0)),
        RowSection(Named("B&Q"), count = 1, total = Amount(1.0)),
        RowSection(Named("Co-op"), count = 4, total = Amount(118.0)),
      )
    assertThat(rows).each { it.transform { row -> row.balance }.isNull() }
    assertThat(rows.first { it.split == Parent }.children.size).isEqualTo(2)
    assertThat(down).isEqualTo(rows)
    assertThat(up).isEqualTo(rows)
  }

  @Test
  fun `Reconciled rows stay hidden when sorted`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()
    val spec = TransactionsSpec(SpecificAccount(AccountId("c")))

    // when
    val rows = pagingSource(spec, TransactionSort(Field.Amount), hideReconciled = true).whole()

    // then
    assertThat(rows.map { it.id.toString() }).containsExactly("t5", "t2", "p")
  }

  @Test
  fun `Narrowed lists hold the same rows in any order`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()
    transactions.insertTransaction("u1", "a", null, "a", date = DATE_1, amount = 4.0)
    transactions.insertTransaction("u2", "b", null, "c", date = DATE_2, amount = 2.0)
    tags.insert(id = TagId("food"), tag = "food", color = null, description = null)
    val specs =
      mapOf(
        "tag" to TransactionsSpec(tagSpec = TagSpec.SpecificTag(TagId("food"))),
        "category" to
          TransactionsSpec(categorySpec = CategorySpec.SpecificCategory(CategoryId("a"))),
        "uncategorised" to TransactionsSpec(categorySpec = Uncategorised),
        "filtered" to
          TransactionsSpec(
            filtered = FilteredSpec.SpecificIds("Synced", listOf("t1", "t2").map(::TransactionId)),
          ),
      )

    specs.forEach { [name, spec] ->
      // when
      val newest = pagingSource(spec).whole()
      val oldest = pagingSource(spec, OLDEST_FIRST).whole()
      val byAmount = pagingSource(spec, TransactionSort(Field.Amount)).whole()

      // then
      assertThat(newest.size > 1, name).isTrue()
      assertThat(oldest, name).isEqualTo(newest.reversed())
      assertThat(byAmount.map { it.copy(section = null) }, name)
        .isEqualTo(newest.sortedBy { it.amount.toLong() })
    }
  }

  @Test
  fun `A sorted search only shows and counts matching split parts`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()

    // when
    val rows =
      pagingSource(
          TransactionsSpec(AllAccounts),
          TransactionSort(Category),
          search = TransactionSearch(text = "building"),
        )
        .whole()

    // then
    assertThat(rows.map { it.id.toString() to it.section })
      .containsExactly(
        "t6" to RowSection(Named("Building"), count = 1, total = Amount(1.0)),
        "p" to RowSection(Named(null), count = 1, total = Amount(40.0)),
      )
    assertThat(rows.last().children.map { it.id.toString() }).containsExactly("p2")
  }

  @Test
  fun `Changing the sort reorders the list and hides the running balance`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()

    viewModel.showRunningBalance.test {
      assertThat(awaitItem()).isEqualTo(true)

      // when
      viewModel.setSort(TransactionSort(Field.Amount))

      // then
      assertThat(awaitItem()).isEqualTo(false)
      assertThat(snapshotIds()).containsExactly("t3", "t6", "t5", "t4", "t1", "t2", "p")

      // when
      viewModel.setSort(OLDEST_FIRST)

      // then
      assertThat(awaitItem()).isEqualTo(true)
      assertThat(snapshotIds()).containsExactly("t2", "t1", "t4", "t3", "t6", "t5", "p")
    }
  }

  @Test
  fun `An edit sorts the list again`() = runTest {
    // given
    buildViewModel(AllAccounts)
    insertMixture()
    viewModel.setSort(TransactionSort(Field.Amount))
    advanceUntilIdle()
    assertThat(snapshotIds().first()).isEqualTo("t3")

    // when
    sync.sendMessages(listOf(localChange("transactions", row = "t6", "amount", -5000L)))
    advanceUntilIdle()

    // then
    assertThat(snapshotIds().first()).isEqualTo("t6")
  }

  @Test
  fun `A list keeps its sort when reopened and other lists keep theirs`() = runTest {
    // given
    val account = SpecificAccount(AccountId("a"))
    buildViewModel(account)
    val sort = TransactionSort(Payee)

    // when
    viewModel.setSort(sort)
    val reopened = factory.create(TransactionsSpec(account))
    val other = factory.create(TransactionsSpec(AllAccounts))

    // then
    reopened.sort.test { assertThat(awaitItem()).isEqualTo(sort) }
    other.sort.test { assertThat(awaitItem()).isEqualTo(Default) }
    assertThat(viewModel.sortFields).doesNotContain(Field.Account)
    assertThat(other.sortFields).isEqualTo(Field.Entries)
    reopened.viewModelScope.cancel()
    other.viewModelScope.cancel()
  }

  // Newest first in every account: t6, t5 and p on the last day, then t3, t4, t1 and t2
  private suspend fun TestScope.insertMixture() {
    with(transactions) {
      insertTransaction("t1", "a", "a", "a", notes = "#food", date = DATE_1, amount = 10.0)
      insertTransaction("t2", "c", "a", "c", notes = "#food", date = DATE_1, amount = 20.0)
      insertTransaction("t3", "c", "c", "c", date = DATE_2, amount = -5.0)
      insertTransaction("t4", "a", "a", "a", date = DATE_2, amount = 7.0)
      insertTransaction("p", "c", null, "c", date = DATE_3, amount = 100.0, isParent = true)
      insertTransaction("p1", "c", "a", "c", date = DATE_3, amount = 60.0, parent = "p")
      insertTransaction(
        id = "p2",
        account = "c",
        category = "b",
        payee = "c",
        notes = "#food",
        date = DATE_3,
        amount = 40.0,
        parent = "p",
      )
      insertTransaction("t5", "c", "c", "c", date = DATE_3, amount = 3.0)
      insertTransaction("t6", "b", "b", "b", date = DATE_3, amount = 1.0)
    }
    sync.sendMessages(listOf(localChange("transactions", row = "t3", "reconciled", true)))
    advanceUntilIdle()
  }

  private suspend fun snapshotIds() = viewModel.pagingData.asSnapshot().map { it.id.toString() }

  private fun pagingSource(
    spec: TransactionsSpec,
    sort: TransactionSort = Default,
    hideReconciled: Boolean = false,
    search: TransactionSearch? = null,
  ) =
    TransactionsPagingSource(
      transactionDao = transactions,
      matcher = TransactionMatcherImpl(transactions),
      sorter = sorter,
      tagsDao = tags,
      spec = spec,
      hideReconciled = hideReconciled,
      search = search,
      sort = sort,
    )

  private suspend fun <K : Any> PagingSource<K, Transaction>.whole(): List<Transaction> =
    load(LoadParams.Refresh(null, 50, false)).asPage().data

  private companion object {
    val OLDEST_FIRST = TransactionSort(Date, Ascending)
  }
}

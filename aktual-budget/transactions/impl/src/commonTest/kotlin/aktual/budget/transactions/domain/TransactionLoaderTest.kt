package aktual.budget.transactions.domain

import aktual.budget.db.dao.TransactionDetail
import aktual.budget.db.dao.TransactionRow
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.TransactionId
import aktual.test.TestCalendar
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

internal class TransactionLoaderTest {
  @Test
  fun `Load a transaction with its names and cleared state`() = runWriterTest {
    insertAccount(ACCOUNT)
    insertCategory(GROCERIES, name = "Groceries")
    val id = writer.write {
      val payee = insertPayee("Tesco")
      insert(
        NewTransaction(
          account = ACCOUNT,
          date = DATE,
          amount = Amount(-1234),
          payee = payee,
          category = GROCERIES,
          notes = "Weekly shop",
          cleared = false,
        ),
      )
    }

    val loaded = loader().load(id)

    assertThat(loaded).isNotNull().all {
      prop(LoadedTransaction::children).isEmpty()
      prop(LoadedTransaction::detail).prop(TransactionDetail::cleared).isFalse()
      prop(LoadedTransaction::detail).prop(TransactionDetail::reconciled).isFalse()
      prop(LoadedTransaction::detail).prop(TransactionDetail::parent).isNull()
      prop(LoadedTransaction::detail).prop(TransactionDetail::row).all {
        prop(TransactionRow::id).isEqualTo(id)
        prop(TransactionRow::accountName).isEqualTo(ACCOUNT.value)
        prop(TransactionRow::payeeName).isEqualTo("Tesco")
        prop(TransactionRow::categoryName).isEqualTo("Groceries")
        prop(TransactionRow::notes).isEqualTo("Weekly shop")
        prop(TransactionRow::amount).isEqualTo(-1234L)
      }
    }
  }

  @Test
  fun `Load a split parent with its parts`() = runWriterTest {
    val [parent, children] = insertSplit()

    val loaded = loader().load(parent)

    assertThat(loaded).isNotNull().all {
      prop(LoadedTransaction::detail)
        .prop(TransactionDetail::row)
        .prop(TransactionRow::id)
        .isEqualTo(parent)
      prop(LoadedTransaction::detail)
        .prop(TransactionDetail::row)
        .prop(TransactionRow::isParent)
        .isTrue()
      prop(LoadedTransaction::children)
        .transform { rows -> rows.map { it.id } }
        .containsExactly(*children.toTypedArray())
      prop(LoadedTransaction::parts)
        .containsExactly(
          SplitPart(children[0], Amount(-1000), category = GROCERIES, sortOrder = 2),
          SplitPart(children[1], Amount(-2000), category = HOUSEHOLD, sortOrder = 1),
        )
    }
  }

  @Test
  fun `Saving a split's changes writes its parts`() = runWriterTest {
    val [parent, children] = insertSplit()
    val saved = checkNotNull(loader().load(parent)).draft
    val draft =
      saved
        .withoutPart(children[1])
        .addPart { TransactionId("added") }
        .fillRemaining(TransactionId("added"))

    writer.write { transactionDiff(parent, saved, draft)?.let { write(it) } }

    assertThat(loader().load(parent)?.parts)
      .isEqualTo(
        listOf(
          SplitPart(children[0], Amount(-1000), category = GROCERIES, sortOrder = 2),
          SplitPart(TransactionId("added"), Amount(-2000), sortOrder = 1),
        ),
      )
  }

  @Test
  fun `A split part loads as its whole split`() = runWriterTest {
    val [parent, children] = insertSplit()

    val loaded = loader().load(children.first())

    assertThat(loaded).isNotNull().all {
      prop(LoadedTransaction::detail)
        .prop(TransactionDetail::row)
        .prop(TransactionRow::id)
        .isEqualTo(parent)
      prop(LoadedTransaction::children)
        .transform { rows -> rows.map { it.id } }
        .containsExactly(*children.toTypedArray())
    }
  }

  @Test
  fun `Balance after counts the transaction and everything older in its account`() = runWriterTest {
    insertAccount(ACCOUNT)
    insertAccount(OTHER)
    val ids = writer.write {
      listOf(
        insert(
          NewTransaction(account = ACCOUNT, date = LocalDate(2026, 9, 14), amount = Amount(100)),
        ),
        insert(NewTransaction(account = ACCOUNT, date = DATE, amount = Amount(20), sortOrder = 1)),
        insert(NewTransaction(account = ACCOUNT, date = DATE, amount = Amount(3), sortOrder = 2)),
        insert(NewTransaction(account = OTHER, date = DATE, amount = Amount(4000))),
      )
    }

    assertThat(ids.map { loader().load(it)?.balanceAfter }).containsExactly(100L, 120L, 123L, 4000L)
  }

  @Test
  fun `Balance before leaves the transaction out, wherever it's moved`() = runWriterTest {
    insertAccount(ACCOUNT)
    insertAccount(OTHER)
    val [older, middle, newer] =
      writer.write {
        listOf(
          insert(
            NewTransaction(
              account = ACCOUNT,
              date = LocalDate(2026, 9, 14),
              amount = Amount(100),
              sortOrder = 0,
            ),
          ),
          insert(
            NewTransaction(account = ACCOUNT, date = DATE, amount = Amount(20), sortOrder = 1),
          ),
          insert(NewTransaction(account = ACCOUNT, date = DATE, amount = Amount(3), sortOrder = 2)),
        )
      }
    writer.write { insert(NewTransaction(account = OTHER, date = DATE, amount = Amount(4000))) }

    suspend fun before(id: TransactionId, account: AccountId, date: LocalDate) =
      loader().observeBalances(id, account, date).first().before

    assertThat(before(middle, ACCOUNT, DATE)).isEqualTo(Amount(100))
    assertThat(before(newer, ACCOUNT, DATE)).isEqualTo(Amount(120))
    assertThat(before(older, ACCOUNT, DATE)).isEqualTo(Amount(0))
    assertThat(before(newer, ACCOUNT, LocalDate(2026, 9, 1))).isEqualTo(Amount(0))
    assertThat(before(older, ACCOUNT, LocalDate(2026, 12, 1))).isEqualTo(Amount(23))
    assertThat(before(older, OTHER, LocalDate(2026, 12, 1))).isEqualTo(Amount(4000))
  }

  @Test
  fun `Balance today counts later transactions, but not future ones`() = runWriterTest {
    insertAccount(ACCOUNT)
    val growth = writer.write {
      insert(NewTransaction(account = ACCOUNT, date = LocalDate(2026, 9, 1), amount = Amount(500)))
      val id = insert(NewTransaction(account = ACCOUNT, date = DATE, amount = Amount(50)))
      insert(NewTransaction(account = ACCOUNT, date = TODAY, amount = Amount(20)))
      insert(NewTransaction(account = ACCOUNT, date = TOMORROW, amount = Amount(3)))
      id
    }

    suspend fun balances(id: TransactionId?, date: LocalDate) =
      loader().observeBalances(id, ACCOUNT, date).first()

    assertThat(balances(growth, DATE)).isEqualTo(OtherBalances(Amount(500), today = Amount(520)))
    assertThat(balances(growth, TODAY).today).isEqualTo(Amount(520))
    assertThat(balances(growth, TOMORROW).today).isNull()
    // A new transaction goes after the ones already on its date
    assertThat(balances(null, DATE)).isEqualTo(OtherBalances(Amount(550), today = Amount(570)))
    assertThat(balances(null, TOMORROW)).isEqualTo(OtherBalances(Amount(573), today = null))
  }

  @Test
  fun `Missing and deleted transactions load as null`() = runWriterTest {
    insertAccount(ACCOUNT)
    val id = writer.write { insert(NewTransaction(account = ACCOUNT, date = DATE)) }
    writer.write { delete(id) }

    assertThat(loader().load(id)).isNull()
    assertThat(loader().load(TransactionId("missing"))).isNull()
  }

  @Test
  fun `Observing reloads on changes`() = runWriterTest {
    insertAccount(ACCOUNT)
    val id = writer.write { insert(NewTransaction(account = ACCOUNT, date = DATE, notes = "a")) }

    loader().observe(id).test {
      assertThat(awaitItem()?.detail?.row?.notes).isEqualTo("a")

      writer.write { update(TransactionUpdate(id, notes = Patch.To("b"))) }
      assertThat(awaitItem()?.detail?.row?.notes).isEqualTo("b")

      writer.write { delete(id) }
      assertThat(awaitItem()).isNull()
    }
  }

  private fun WriterTestScope.loader() = TransactionLoaderImpl(transactionDao, TestCalendar(TODAY))

  // A parent and its two parts, newest part first as childrenOf() orders them
  private suspend fun WriterTestScope.insertSplit(): Pair<TransactionId, List<TransactionId>> {
    insertAccount(ACCOUNT)
    insertCategory(GROCERIES, name = "Groceries")
    insertCategory(HOUSEHOLD, name = "Household")
    return writer.write {
      val parent =
        insert(
          NewTransaction(account = ACCOUNT, date = DATE, amount = Amount(-3000), isParent = true),
        )
      val child1 =
        insert(
          NewTransaction(
            account = ACCOUNT,
            date = DATE,
            amount = Amount(-1000),
            category = GROCERIES,
            parentId = parent,
            sortOrder = 2,
          ),
        )
      val child2 =
        insert(
          NewTransaction(
            account = ACCOUNT,
            date = DATE,
            amount = Amount(-2000),
            category = HOUSEHOLD,
            parentId = parent,
            sortOrder = 1,
          ),
        )
      parent to listOf(child1, child2)
    }
  }

  private companion object {
    val ACCOUNT = AccountId("account")
    val OTHER = AccountId("other")
    val GROCERIES = CategoryId("groceries")
    val HOUSEHOLD = CategoryId("household")
    val DATE = LocalDate(2026, 9, 15)
    val TODAY = LocalDate(2026, 9, 20)
    val TOMORROW = LocalDate(2026, 9, 21)
  }
}

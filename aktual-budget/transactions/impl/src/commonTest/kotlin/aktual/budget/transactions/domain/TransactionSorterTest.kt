package aktual.budget.transactions.domain

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.PayeeId
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionSort
import aktual.budget.model.TransactionSort.Field
import aktual.budget.transactions.domain.TransactionSection.Money
import aktual.budget.transactions.domain.TransactionSection.Named
import aktual.budget.transactions.domain.TransactionSection.Noted
import aktual.budget.transactions.domain.TransactionSection.Status
import aktual.budget.transactions.domain.TransactionSection.Year
import aktual.test.TestCoroutineContexts
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlinx.datetime.LocalDate

internal class TransactionSorterTest {
  @Test
  fun `Dates sort newest first by default in a section per year`() = runWriterTest {
    insertAccount(ACCOUNT)
    val old = add(LocalDate(2025, 12, 31), amount = -1)
    val middle = add(LocalDate(2026, 1, 1), amount = -2)
    val new = add(LocalDate(2026, 1, 2), amount = -4)

    assertThat(sort(TransactionSort.Default, listOf(old, middle, new)))
      .containsExactly(
        section(Year(2026), -6, listOf(new, middle)),
        section(Year(2025), -1, listOf(old)),
      )
  }

  @Test
  fun `Oldest first is the exact reverse of newest first`() = runWriterTest {
    insertAccount(ACCOUNT)
    val first = add(DATE, sortOrder = 1)
    val second = add(DATE, sortOrder = 2)
    val third = add(DATE, sortOrder = 3)

    assertThat(sort(TransactionSort(Field.Date), listOf(first, second, third)))
      .containsExactly(section(Year(2026), 0, listOf(third, second, first)))
    assertThat(sort(TransactionSort(Field.Date, Ascending), listOf(first, second, third)))
      .containsExactly(section(Year(2026), 0, listOf(first, second, third)))
  }

  @Test
  fun `Payees sort ignoring case with ties newest first and blanks last`() = runWriterTest {
    insertAccount(ACCOUNT)
    val tesco = payee("tesco")
    val argos = payee("Argos")
    val zara = payee("Zara")
    val none = add(day(9))
    val tescoOld = add(day(1), payee = tesco)
    val zaraOnly = add(day(2), payee = zara)
    val argosOnly = add(day(3), payee = argos)
    val tescoNew = add(day(4), payee = tesco)
    val ids = listOf(none, tescoOld, zaraOnly, argosOnly, tescoNew)

    assertThat(sort(TransactionSort(Field.Payee), ids))
      .containsExactly(
        section(Named("Argos"), 0, listOf(argosOnly)),
        section(Named("tesco"), 0, listOf(tescoNew, tescoOld)),
        section(Named("Zara"), 0, listOf(zaraOnly)),
        section(Named(null), 0, listOf(none)),
      )
    assertThat(sort(TransactionSort(Field.Payee, Descending), ids))
      .containsExactly(
        section(Named("Zara"), 0, listOf(zaraOnly)),
        section(Named("tesco"), 0, listOf(tescoNew, tescoOld)),
        section(Named("Argos"), 0, listOf(argosOnly)),
        section(Named(null), 0, listOf(none)),
      )
  }

  @Test
  fun `Names that only differ by case keep a section each`() = runWriterTest {
    insertAccount(ACCOUNT)
    val upper = payee("Tesco")
    val lower = payee("tesco")
    val a = add(day(1), payee = upper)
    val b = add(day(2), payee = lower)
    val c = add(day(3), payee = upper)

    assertThat(sort(TransactionSort(Field.Payee), listOf(a, b, c)))
      .containsExactly(
        section(Named("Tesco"), 0, listOf(c, a)),
        section(Named("tesco"), 0, listOf(b)),
      )
  }

  @Test
  fun `Transfers sort by the other account's name`() = runWriterTest {
    insertAccount(ACCOUNT)
    insertAccount(SAVINGS)
    val transferPayee = writer.write { insertPayee(name = "", transferAccount = SAVINGS) }
    val zara = add(day(2), payee = payee("Zara"))
    val transfer = add(day(1), payee = transferPayee)

    assertThat(sort(TransactionSort(Field.Payee), listOf(zara, transfer)))
      .containsExactly(
        section(Named(SAVINGS.value), 0, listOf(transfer)),
        section(Named("Zara"), 0, listOf(zara)),
      )
  }

  @Test
  fun `Splits sort by the most common payee of their parts`() = runWriterTest {
    insertAccount(ACCOUNT)
    val argos = payee("Argos")
    val tesco = payee("Tesco")
    val split = add(day(1), amount = -6, isParent = true)
    add(day(1), amount = -1, payee = argos, parent = split)
    add(day(1), amount = -2, payee = tesco, parent = split)
    add(day(1), amount = -3, payee = tesco, parent = split)
    val single = add(day(2), amount = -10, payee = argos)

    assertThat(sort(TransactionSort(Field.Payee), listOf(split, single)))
      .containsExactly(
        section(Named("Argos"), -10, listOf(single)),
        section(Named("Tesco"), -6, listOf(split)),
      )
  }

  @Test
  fun `Rows without a category share the last section`() = runWriterTest {
    insertAccount(ACCOUNT)
    insertCategory(GROCERIES, name = "Groceries")
    val split = add(day(1), amount = -5, isParent = true)
    add(day(1), amount = -5, parent = split)
    val uncategorised = add(day(2), amount = -3)
    val groceries = add(day(3), amount = -7, category = GROCERIES)

    assertThat(sort(TransactionSort(Field.Category), listOf(split, uncategorised, groceries)))
      .containsExactly(
        section(Named("Groceries"), -7, listOf(groceries)),
        section(Named(null), -8, listOf(uncategorised, split)),
      )
  }

  @Test
  fun `Accounts sort by name`() = runWriterTest {
    insertAccount(ACCOUNT)
    insertAccount(SAVINGS)
    val savings = add(day(2), account = SAVINGS)
    val current = add(day(1))

    assertThat(sort(TransactionSort(Field.Account), listOf(savings, current)))
      .containsExactly(
        section(Named(ACCOUNT.value), 0, listOf(current)),
        section(Named(SAVINGS.value), 0, listOf(savings)),
      )
  }

  @Test
  fun `Notes sort by text in sections with and without`() = runWriterTest {
    insertAccount(ACCOUNT)
    val none = add(day(4))
    val blank = add(day(3), notes = " ")
    val b = add(day(2), notes = "Bin bags")
    val a = add(day(1), notes = "apples")

    assertThat(sort(TransactionSort(Field.Notes), listOf(none, blank, b, a)))
      .containsExactly(
        section(Noted(true), 0, listOf(a, b)),
        section(Noted(false), 0, listOf(none, blank)),
      )
  }

  @Test
  fun `Amounts sort with the biggest spending first`() = runWriterTest {
    insertAccount(ACCOUNT)
    val small = add(day(1), amount = -5)
    val income = add(day(2), amount = 100)
    val big = add(day(3), amount = -50)

    assertThat(sort(TransactionSort(Field.Amount), listOf(small, income, big)))
      .containsExactly(
        section(Money(isSpending = true), -55, listOf(big, small)),
        section(Money(isSpending = false), 100, listOf(income)),
      )
    assertThat(sort(TransactionSort(Field.Amount, Descending), listOf(small, income, big)))
      .containsExactly(
        section(Money(isSpending = false), 100, listOf(income)),
        section(Money(isSpending = true), -55, listOf(small, big)),
      )
  }

  @Test
  fun `Uncleared sorts first and reconciled last`() = runWriterTest {
    insertAccount(ACCOUNT)
    val reconciled = add(day(3), cleared = true, reconciled = true)
    val cleared = add(day(2), cleared = true)
    val uncleared = add(day(1), cleared = false)

    assertThat(sort(TransactionSort(Field.Cleared), listOf(reconciled, cleared, uncleared)))
      .containsExactly(
        section(Status(Uncleared), 0, listOf(uncleared)),
        section(Status(Cleared), 0, listOf(cleared)),
        section(Status(Reconciled), 0, listOf(reconciled)),
      )
  }

  @Test
  fun `Only a split's matching parts count towards its section`() = runWriterTest {
    insertAccount(ACCOUNT)
    val split = add(day(1), amount = -6, isParent = true)
    val matching = add(day(1), amount = -2, parent = split)
    add(day(1), amount = -4, parent = split)

    val matches = SearchMatches(listOf(split), children = mapOf(matching to split))

    assertThat(sorter().sort(matches, TransactionSort.Default).sections)
      .containsExactly(section(Year(2026), -2, listOf(split)))
  }

  @Test
  fun `A part listed along with its parent isn't counted twice`() = runWriterTest {
    insertAccount(ACCOUNT)
    val split = add(day(1), amount = -6, isParent = true, sortOrder = 2)
    val part = add(day(1), amount = -6, parent = split, sortOrder = 1)

    assertThat(sort(TransactionSort.Default, listOf(split, part)))
      .containsExactly(section(Year(2026), -6, listOf(split, part)))
  }

  @Test
  fun `Lists longer than one query are sorted as a whole`() = runWriterTest {
    insertAccount(ACCOUNT)
    val ids = writer.write {
      List(size = 1000) { i -> insert(NewTransaction(ACCOUNT, DATE, Amount(-i.toLong() - 1))) }
    }

    val sorted = sorter().sort(SearchMatches(ids), TransactionSort(Field.Amount))

    assertThat(sorted.ids).isEqualTo(ids.reversed())
  }

  @Test
  fun `An empty list has no sections`() = runWriterTest {
    assertThat(sort(TransactionSort(Field.Payee), emptyList())).isEmpty()
  }

  private fun WriterTestScope.sorter() =
    TransactionSorterImpl(transactionDao, TestCoroutineContexts(EmptyCoroutineContext))

  private suspend fun WriterTestScope.sort(sort: TransactionSort, ids: List<TransactionId>) =
    sorter().sort(SearchMatches(ids), sort).sections

  private suspend fun WriterTestScope.payee(name: String) = writer.write { insertPayee(name) }

  @Suppress("LongParameterList")
  private suspend fun WriterTestScope.add(
    date: LocalDate,
    amount: Long = 0,
    account: AccountId = ACCOUNT,
    payee: PayeeId? = null,
    category: CategoryId? = null,
    notes: String? = null,
    cleared: Boolean = true,
    reconciled: Boolean = false,
    isParent: Boolean = false,
    parent: TransactionId? = null,
    sortOrder: Long? = null,
  ): TransactionId = writer.write {
    insert(
      NewTransaction(
        account = account,
        date = date,
        amount = Amount(amount),
        payee = payee,
        category = category,
        notes = notes,
        cleared = cleared,
        reconciled = reconciled,
        isParent = isParent,
        parentId = parent,
        sortOrder = sortOrder,
      ),
    )
  }

  private fun section(section: TransactionSection, total: Long, ids: List<TransactionId>) =
    SortedSection(section, ids, Amount(total))

  private companion object {
    val ACCOUNT = AccountId("Current")
    val SAVINGS = AccountId("Savings")
    val GROCERIES = CategoryId("groceries")
    val DATE = LocalDate(2026, 10, 1)

    fun day(day: Int) = LocalDate(2026, 10, day)
  }
}

package aktual.budget.db.dao

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.Categories
import aktual.budget.db.Transactions
import aktual.budget.db.test.buildAccount
import aktual.budget.db.test.insertAccounts
import aktual.budget.db.test.insertRule
import aktual.budget.db.test.insertSchedule
import aktual.budget.db.test.insertScheduleJsonPaths
import aktual.budget.db.test.run
import aktual.budget.db.test.runDriverTest
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.Condition
import aktual.budget.model.PayeeId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.isEqualToMap
import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.test
import assertk.Assert
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class TransactionDaoTest {
  private lateinit var driver: SqlDriver

  @Test
  fun `Categorised transactions aren't uncategorised`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
    transactions.insert("t2", ON_1, category = null, PAYEE, DATE)

    // then
    assertThat(transactions.uncategorisedIds()).containsExactly("t2")
  }

  @Test
  fun `Transfers between on budget accounts aren't uncategorised`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, category = null, TRANSFER_TO_ON_2, DATE)

    // then
    assertThat(transactions.uncategorisedIds()).containsExactly()
  }

  @Test
  fun `Transfers to off budget accounts are uncategorised`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, category = null, TRANSFER_TO_OFF, DATE)

    // then
    assertThat(transactions.uncategorisedIds()).containsExactly("t1")
  }

  @Test
  fun `Transactions in off budget accounts aren't uncategorised`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", OFF, category = null, PAYEE, DATE)
    transactions.insert("t2", OFF, category = null, TRANSFER_TO_ON_1, DATE)

    // then
    assertThat(transactions.uncategorisedIds()).containsExactly()
  }

  @Test
  fun `Split children are uncategorised but their parents aren't`() = runDaoTest { transactions ->
    // given
    transactions.insert("p", ON_1, category = null, PAYEE, DATE, isParent = true)
    transactions.insert("c1", ON_1, category = null, PAYEE, DATE, parent = "p")
    transactions.insert("c2", ON_1, CATEGORY, PAYEE, DATE, parent = "p")

    // then
    assertThat(transactions.uncategorisedIds()).containsExactly("c1")
  }

  @Test
  fun `Starting balances and deleted transactions aren't uncategorised`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, category = null, PAYEE, DATE)
      insertCopy(transactions, id = "t2", copyOf = "t1") { it.copy(starting_balance_flag = true) }
      insertCopy(transactions, id = "t3", copyOf = "t1") { it.copy(tombstone = true) }

      // then
      assertThat(transactions.uncategorisedIds()).containsExactly("t1")
    }

  @Test
  fun `Transactions with a deleted category are uncategorised`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, DELETED_CATEGORY, PAYEE, DATE)

    // then
    assertThat(transactions.uncategorisedIds()).containsExactly("t1")
  }

  @Test
  fun `Uncategorised transactions of one account are paged newest first`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, category = null, PAYEE, DATE)
      transactions.insert("t2", ON_2, category = null, PAYEE, DATE)
      transactions.insert("t3", ON_1, category = null, PAYEE, LocalDate(2026, 1, 2))
      transactions.insert("t4", ON_1, category = null, PAYEE, LocalDate(2026, 1, 3))

      // when
      val first = transactions.getUncategorisedPaged(AccountId(ON_1), limit = 2, offset = 0)
      val second = transactions.getUncategorisedPaged(AccountId(ON_1), limit = 2, offset = 2)

      // then
      assertThat(first.map { it.id.toString() }).containsExactly("t4", "t3")
      assertThat(second.map { it.id.toString() }).containsExactly("t1")
    }

  @Test
  fun `A category's transactions in a month include split parts and skip off budget accounts`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 5))
      transactions.insert("t2", ON_2, CATEGORY, PAYEE, LocalDate(2026, 1, 20))
      transactions.insert("t3", ON_1, CATEGORY, PAYEE, LocalDate(2026, 2, 1))
      transactions.insert("t4", OFF, CATEGORY, PAYEE, LocalDate(2026, 1, 6))
      transactions.insert("t5", ON_1, category = null, PAYEE, LocalDate(2026, 1, 7))
      transactions.insert("p", ON_1, category = null, PAYEE, LocalDate(2026, 1, 8), isParent = true)
      transactions.insert("c1", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 8), parent = "p")
      val january = LocalDate(2026, 1, 1)..LocalDate(2026, 1, 31)

      // when
      val all = transactions.getByCategoryPaged(CategoryId(CATEGORY), january, null, 10, 0)
      val account =
        transactions.getByCategoryPaged(CategoryId(CATEGORY), january, AccountId(ON_1), 10, 0)
      val ids = transactions.getIdsAndNotesByCategory(CategoryId(CATEGORY), january, null)

      // then
      assertThat(all.map { it.id.toString() }).containsExactly("t2", "c1", "t1")
      assertThat(account.map { it.id.toString() }).containsExactly("c1", "t1")
      assertThat(ids.map { it.id.toString() }).containsExactly("t2", "c1", "t1")
    }

  @Test
  fun `Rows of the whole list only need a category if they're uncategorised`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
      transactions.insert("t2", ON_1, category = null, PAYEE, DATE)
      transactions.insert("t3", ON_1, category = null, TRANSFER_TO_ON_2, DATE)
      transactions.insert("t4", OFF, category = null, PAYEE, DATE)
      transactions.insert("t5", ON_1, category = null, PAYEE, DATE, isParent = true)

      // when
      val rows = transactions.getPaged(limit = 10, offset = 0).rows

      // then
      assertThat(rows.associate { it.id.toString() to it.needsCategory })
        .isEqualToMap("t1" to false, "t2" to true, "t3" to false, "t4" to false, "t5" to false)
    }

  @Test
  fun `Rows are off budget by their account and transfers by their payee`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
      transactions.insert("t2", ON_1, category = null, TRANSFER_TO_ON_2, DATE)
      transactions.insert("t3", ON_1, category = null, TRANSFER_TO_OFF, DATE)
      transactions.insert("t4", OFF, category = null, PAYEE, DATE)
      transactions.insert("t5", OFF, category = null, TRANSFER_TO_ON_1, DATE)

      // when
      val rows = transactions.getPaged(limit = 10, offset = 0).rows

      // then
      assertThat(rows.associate { it.id.toString() to it.offBudget })
        .isEqualToMap("t1" to false, "t2" to false, "t3" to false, "t4" to true, "t5" to true)
      assertThat(rows.associate { it.id.toString() to it.isTransfer })
        .isEqualToMap("t1" to false, "t2" to true, "t3" to false, "t4" to false, "t5" to true)
    }

  @Test
  fun `Transfers name the account on the other side`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
    transactions.insert("t2", ON_1, category = null, TRANSFER_TO_ON_2, DATE)
    transactions.insert("t3", ON_1, category = null, TRANSFER_TO_OFF, DATE)

    // when
    val rows = transactions.getPaged(limit = 10, offset = 0).rows

    // then
    assertThat(rows.associate { it.id.toString() to it.transferAccountName })
      .isEqualToMap("t1" to null, "t2" to "Savings", "t3" to "Mortgage")
  }

  @Test
  fun `Uncategorised count re-emits as transactions change`() = runDaoTest { transactions ->
    transactions.observeUncategorisedCount().test {
      assertThatNextEmissionIsEqualTo(0L)

      // when
      transactions.insert("t1", ON_1, category = null, PAYEE, DATE)

      // then
      assertThatNextEmissionIsEqualTo(1L)

      // when
      transactions.insert("t2", ON_1, CATEGORY, PAYEE, DATE)
      transactions.insert("t3", ON_2, category = null, PAYEE, DATE)

      // then
      assertThatNextEmissionIsEqualTo(2L)
    }
  }

  @Test
  fun `Paged lists skip split children and keep their parents`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
    transactions.insert("p", ON_1, category = null, PAYEE, DATE, isParent = true)
    transactions.insert("c1", ON_1, CATEGORY, PAYEE, DATE, parent = "p")
    transactions.insert("c2", ON_1, CATEGORY, PAYEE, DATE, parent = "p")
    transactions.insert("t2", ON_2, CATEGORY, PAYEE, DATE)

    // when
    val all = transactions.getPaged(limit = 10, offset = 0).rows
    val account = transactions.getByAccountPaged(AccountId(ON_1), limit = 10, offset = 0).rows

    // then
    assertThat(all.associate { it.id.toString() to it.isParent })
      .isEqualToMap("p" to true, "t1" to false, "t2" to false)
    assertThat(account.map { it.id.toString() }).containsExactly("p", "t1")
  }

  @Test
  fun `Account groups split open accounts by budget and keep closed ones apart`() =
    runDaoTest { transactions ->
      // given
      insertAccounts(buildAccount(id = AccountId(CLOSED), name = "Closed", offBudget = true))
      accountsQueries.withoutResult { closeAccount(AccountId(CLOSED)) }
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE, amount = 10.0)
      transactions.insert("t2", ON_2, CATEGORY, PAYEE, DATE, amount = 20.0)
      transactions.insert("t3", OFF, category = null, PAYEE, DATE, amount = 5.0)
      transactions.insert("t4", CLOSED, category = null, PAYEE, DATE, amount = 1.0)

      // when
      val onBudget = transactions.getByGroupPaged(OnBudget, limit = 10, offset = 0)
      val offBudget = transactions.getByGroupPaged(OffBudget, limit = 10, offset = 0)
      val closed = transactions.getByGroupPaged(Closed, limit = 10, offset = 0)

      // then
      assertThat(onBudget.rows.map { it.id.toString() }).containsExactly("t1", "t2")
      assertThat(onBudget.balances.first()).isEqualTo(3000L)
      assertThat(offBudget.rows.map { it.id.toString() }).containsExactly("t3")
      assertThat(offBudget.balances.first()).isEqualTo(500L)
      assertThat(closed.rows.map { it.id.toString() }).containsExactly("t4")
      assertThat(closed.balances.first()).isEqualTo(100L)
      assertThat(transactions.getIdsAndNotesByGroup(OnBudget).map { it.id.toString() })
        .containsExactly("t1", "t2")
    }

  @Test
  fun `A split above the offset doesn't shift the balance`() = runDaoTest { transactions ->
    // given
    val newest = LocalDate(2026, 1, 2)
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE, amount = 10.0)
    transactions.insert("t2", ON_1, CATEGORY, PAYEE, DATE, amount = 20.0)
    transactions.insert("p", ON_1, category = null, PAYEE, newest, amount = 100.0, isParent = true)
    transactions.insert("c1", ON_1, CATEGORY, PAYEE, newest, amount = 60.0, parent = "p")
    transactions.insert("c2", ON_1, CATEGORY, PAYEE, newest, amount = 40.0, parent = "p")

    // when
    val all = transactions.getPaged(limit = 1, offset = 1)
    val account = transactions.getByAccountPaged(AccountId(ON_1), limit = 1, offset = 1)

    // then
    assertThat(all.rows.map { it.id.toString() }).containsExactly("t1")
    assertThat(all.balances.first()).isEqualTo(3000L)
    assertThat(account.rows.map { it.id.toString() }).containsExactly("t1")
    assertThat(account.balances.first()).isEqualTo(3000L)
  }

  @Test
  fun `A known balance gives the same page as summing the table`() = runDaoTest { transactions ->
    // given
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 1), amount = 10.0)
    transactions.insert("t2", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 2), amount = 20.0)
    transactions.insert("t3", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 3), amount = 5.0)
    transactions.insert("t4", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 4), amount = 7.0)
    val account = AccountId(ON_1)

    // when
    val all = transactions.getPaged(limit = 2, offset = 1)
    val byAccount = transactions.getByAccountPaged(account, limit = 2, offset = 1)
    val byGroup = transactions.getByGroupPaged(OnBudget, limit = 2, offset = 1)

    // then the balance after t3 carried down, or after t1 carried up, gives the same page
    val top = KnownBalance.Top(3500L)
    val below = KnownBalance.Below(1000L)
    assertThat(all.balances).containsExactly(3500L, 3000L)
    assertThat(all.top).isEqualTo(3500L)
    assertThat(transactions.getPaged(limit = 2, offset = 1, known = top)).isEqualTo(all)
    assertThat(transactions.getPaged(limit = 2, offset = 1, known = below)).isEqualTo(all)
    assertThat(transactions.getByAccountPaged(account, 2, 1, known = top)).isEqualTo(byAccount)
    assertThat(transactions.getByAccountPaged(account, 2, 1, known = below)).isEqualTo(byAccount)
    assertThat(transactions.getByGroupPaged(OnBudget, 2, 1, known = top)).isEqualTo(byGroup)
    assertThat(transactions.getByGroupPaged(OnBudget, 2, 1, known = below)).isEqualTo(byGroup)
  }

  @Test
  fun `Hiding reconciled rows keeps the balances of the whole account`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 1), amount = 10.0)
      transactions.insert("t2", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 2), amount = 20.0)
      insertCopy(transactions, id = "r", copyOf = "t2") {
        it.copy(date = LocalDate(2026, 1, 3), reconciled = true)
      }
      transactions.insert("t3", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 4), amount = 5.0)

      // when
      val shown = transactions.getByAccountPaged(AccountId(ON_1), limit = 10, offset = 0)
      val hidden = transactions.getByAccountPaged(AccountId(ON_1), limit = 10, offset = 0, true)

      // then
      assertThat(shown.rows.map { it.id.toString() }).containsExactly("t3", "r", "t2", "t1")
      assertThat(shown.balances).containsExactly(5500L, 5000L, 3000L, 1000L)
      assertThat(hidden.rows.map { it.id.toString() }).containsExactly("t3", "t2", "t1")
      assertThat(hidden.balances).containsExactly(5500L, 3000L, 1000L)
    }

  @Test
  fun `Cleared balances split the account by cleared state and count what to lock`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE, amount = 10.0)
      insertCopy(transactions, id = "c", copyOf = "t1") { it.copy(cleared = true) }
      insertCopy(transactions, id = "u", copyOf = "t1") {
        it.copy(cleared = false, amount = Amount(-300L))
      }
      insertCopy(transactions, id = "r", copyOf = "t1") {
        it.copy(cleared = true, reconciled = true)
      }
      transactions.insert("t2", ON_2, CATEGORY, PAYEE, DATE, amount = 20.0)
      insertCopy(transactions, id = "o", copyOf = "t2") { it.copy(cleared = true) }

      // then
      transactions.observeClearedBalances(AccountId(ON_1)).test {
        assertThatNextEmissionIsEqualTo(
          ClearedBalances(cleared = 2000L, uncleared = -300L, toLock = 1L),
        )
      }
    }

  @Test
  fun `Children of a split are live and in entry order`() = runDaoTest { transactions ->
    // given
    transactions.insert("p", ON_1, category = null, PAYEE, DATE, isParent = true)
    transactions.insert("c1", ON_1, CATEGORY, PAYEE, DATE, parent = "p")
    transactions.insert("c2", ON_1, CATEGORY, PAYEE, DATE, parent = "p")
    transactions.insert("c3", ON_1, category = null, PAYEE, DATE, parent = "p")
    insertCopy(transactions, id = "c4", copyOf = "c1") { it.copy(tombstone = true) }
    insertCopy(transactions, id = "c0", copyOf = "c1") { it.copy(sort_order = MAX_VALUE) }
    insertCopy(transactions, id = "dead", copyOf = "p") { it.copy(tombstone = true) }
    transactions.insert("d1", ON_1, CATEGORY, PAYEE, DATE, parent = "dead")
    transactions.insert("other", ON_1, category = null, PAYEE, DATE, isParent = true)
    transactions.insert("o1", ON_1, CATEGORY, PAYEE, DATE, parent = "other")

    // when
    val children = transactions.childrenOf(listOf(TransactionId("p"), TransactionId("dead")))

    // then
    assertThat(children.mapValues { [_, rows] -> rows.map { it.id.toString() } })
      .isEqualToMap(TransactionId("p") to listOf("c0", "c1", "c2", "c3"))
    assertThat(children.getValue(TransactionId("p")).map { it.needsCategory })
      .containsExactly(false, false, false, true)
  }

  @Test
  fun `Only an unbalanced split parent has a split difference`() = runDaoTest { transactions ->
    // given
    val unbalanced = splitError(difference = 500)
    val unknown = buildJsonObject { put("type", "SomethingElse") }
    transactions.insert(
      "p",
      ON_1,
      category = null,
      PAYEE,
      DATE,
      isParent = true,
      error = unbalanced,
    )
    transactions.insert("c", ON_1, CATEGORY, PAYEE, DATE, parent = "p", error = unbalanced)
    transactions.insert("q", ON_1, category = null, PAYEE, DATE, isParent = true)
    transactions.insert("r", ON_1, category = null, PAYEE, DATE, isParent = true, error = unknown)
    transactions.insert(
      id = "s",
      account = ON_1,
      category = null,
      payee = PAYEE,
      date = DATE,
      isParent = true,
      error = splitError(difference = 0),
    )

    // when
    val rows = transactions.getPaged(limit = 10, offset = 0).rows
    val children = transactions.childrenOf(listOf(TransactionId("p"))).getValue(TransactionId("p"))

    // then
    assertThat(rows.associate { it.id.toString() to it.splitDifference })
      .isEqualToMap("p" to 500L, "q" to null, "r" to null, "s" to null)
    assertThat(children).extracting(TransactionRow::splitDifference).containsExactly(null)
  }

  @Test
  fun `Rows from a schedule say whether it recurs`() = runDaoTest { transactions ->
    // given
    insertSchedule("recurring", RECURRING_DATE)
    insertSchedule("once", ONCE_DATE)
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE, schedule = "recurring")
    transactions.insert("t2", ON_1, CATEGORY, PAYEE, DATE, schedule = "once")
    transactions.insert("t3", ON_1, CATEGORY, PAYEE, DATE)

    // when
    val rows = transactions.getPaged(limit = 10, offset = 0).rows

    // then
    assertThat(rows.associate { it.id.toString() to it.scheduleRecurring })
      .isEqualToMap("t1" to true, "t2" to false, "t3" to null)
  }

  @Test
  fun `Ids by schedule only include that schedule's transactions newest first`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE, schedule = "rent")
      transactions.insert("t2", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 2), schedule = "rent")
      transactions.insert("t3", ON_1, CATEGORY, PAYEE, DATE, schedule = "other")
      transactions.insert("t4", ON_1, CATEGORY, PAYEE, DATE)

      // when
      val ids = transactions.getIdsBySchedule(ScheduleId("rent"))

      // then
      assertThat(ids.map { it.toString() }).containsExactly("t2", "t1")
    }

  @Test
  fun `Sorting ids puts them in list order and drops deleted or unknown ones`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
      transactions.insert("t2", ON_2, CATEGORY, PAYEE, LocalDate(2026, 1, 3))
      transactions.insert("t3", ON_1, CATEGORY, PAYEE, LocalDate(2026, 1, 2))
      insertCopy(transactions, id = "t4", copyOf = "t1") { it.copy(tombstone = true) }

      // when
      val ids = transactions.sortIds(listOf("t1", "t4", "missing", "t2", "t3").map(::TransactionId))

      // then
      assertThat(ids.map { it.toString() }).containsExactly("t2", "t3", "t1")
    }

  @Test
  fun `Notes lists include split parts with their parent and skip deleted rows`() =
    runDaoTest { transactions ->
      // given
      val split = LocalDate(2026, 1, 2)
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE, notes = "#a")
      transactions.insert("p", ON_1, null, PAYEE, split, notes = "split", isParent = true)
      transactions.insert("c1", ON_1, CATEGORY, PAYEE, split, notes = "#b", parent = "p")
      transactions.insert("t2", ON_2, CATEGORY, PAYEE, LocalDate(2026, 1, 3))
      transactions.insert("gone", ON_1, CATEGORY, PAYEE, DATE, notes = "#gone")
      transactions.insert("dead", ON_1, null, PAYEE, DATE, isParent = true)
      transactions.insert("orphan", ON_1, CATEGORY, PAYEE, DATE, notes = "#orphan", parent = "dead")
      driver.run("UPDATE transactions SET tombstone = 1 WHERE id IN ('gone', 'dead')")

      // when
      val all = transactions.getIdsAndNotes()
      val account = transactions.getIdsAndNotesByAccount(AccountId(ON_1))

      // then
      assertThat(all)
        .containsExactly(
          notes("t2", null),
          notes("c1", "#b", parent = "p", parentNotes = "split"),
          notes("p", "split"),
          notes("t1", "#a"),
        )
      assertThat(account)
        .containsExactly(
          notes("c1", "#b", parent = "p", parentNotes = "split"),
          notes("p", "split"),
          notes("t1", "#a"),
        )
      assertThat(transactions.getNotesContainingHash()).containsExactlyInAnyOrder("#a", "#b")
    }

  @Test
  fun `List ids are the rows the paged lists show`() = runDaoTest { transactions ->
    // given
    insertAccounts(buildAccount(id = AccountId(DELETED_ACCOUNT), name = "Deleted"))
    driver.run("UPDATE accounts SET tombstone = 1 WHERE id = '$DELETED_ACCOUNT'")
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
    transactions.insert("t2", DELETED_ACCOUNT, CATEGORY, PAYEE, DATE)
    transactions.insert("p", ON_1, null, PAYEE, DATE, isParent = true)
    transactions.insert("c1", ON_1, CATEGORY, PAYEE, DATE, parent = "p")
    transactions.insert("locked", ON_1, CATEGORY, PAYEE, DATE)
    driver.run("UPDATE transactions SET reconciled = 1 WHERE id = 'locked'")
    val account = AccountId(ON_1)

    // then
    assertThat(transactions.getListIds())
      .isSameRowsAs(transactions.getPaged(limit = 50, offset = 0))
    assertThat(transactions.getListIds(group = OnBudget))
      .isSameRowsAs(transactions.getByGroupPaged(OnBudget, limit = 50, offset = 0))
    listOf(false, true).forEach { hide ->
      assertThat(transactions.getListIds(account, hideReconciled = hide))
        .isSameRowsAs(transactions.getByAccountPaged(account, 50, 0, hideReconciled = hide))
    }
    assertThat(transactions.getListIds(account, hideReconciled = true).map { it.toString() })
      .containsExactlyInAnyOrder("t1", "p")
  }

  @Test
  fun `Notes lists of an account or group skip deleted accounts`() = runDaoTest { transactions ->
    // given
    insertAccounts(buildAccount(id = AccountId(DELETED_ACCOUNT), name = "Deleted"))
    driver.run("UPDATE accounts SET tombstone = 1 WHERE id = '$DELETED_ACCOUNT'")
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
    transactions.insert("t2", DELETED_ACCOUNT, CATEGORY, PAYEE, DATE)

    // then
    assertThat(transactions.getIdsAndNotes().map { it.id.toString() }).containsExactly("t1", "t2")
    assertThat(transactions.getIdsAndNotesByAccount(AccountId(DELETED_ACCOUNT))).isEmpty()
    assertThat(transactions.getIdsAndNotesByGroup(OnBudget).map { it.id.toString() })
      .containsExactly("t1")
  }

  @Test
  fun `Filter rows match id sets exactly so an underscore isn't a wildcard`() =
    runDaoTest { transactions ->
      // given
      CategoryDao(this).insert(CategoryId("a_c"), "Underscore")
      CategoryDao(this).insert(CategoryId("abc"), "Letters")
      PayeeDao(this).insert(PayeeId("p_1"), "Underscore")
      PayeeDao(this).insert(PayeeId("px1"), "Letters")
      transactions.insert("t1", ON_1, "a_c", PAYEE, DATE)
      transactions.insert("t2", ON_1, "abc", PAYEE, DATE)
      transactions.insert("t3", ON_2, CATEGORY, "p_1", DATE)
      transactions.insert("t4", ON_2, CATEGORY, "px1", DATE)

      // then
      assertThat(transactions.filterIds(RowBounds(categories = setOf(CategoryId("a_c")))))
        .containsExactly("t1")
      assertThat(transactions.filterIds(RowBounds(payees = setOf(PayeeId("p_1")))))
        .containsExactly("t3")
      assertThat(transactions.filterIds(RowBounds(accounts = setOf(AccountId(ON_2)))))
        .containsExactlyInAnyOrder("t3", "t4")
    }

  @Test
  fun `Filter rows without a category only match when categories aren't narrowed`() =
    runDaoTest { transactions ->
      // given
      transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
      transactions.insert("t2", ON_1, category = null, PAYEE, DATE)

      // then
      assertThat(transactions.filterIds(RowBounds())).containsExactlyInAnyOrder("t1", "t2")
      assertThat(transactions.filterIds(RowBounds(categories = setOf(CategoryId(CATEGORY)))))
        .containsExactly("t1")
    }

  @Test
  fun `Filter rows keep the parent of a matching split part but not its other parts`() =
    runDaoTest { transactions ->
      // given
      CategoryDao(this).insert(CategoryId("other"), "Other")
      transactions.insert("p", ON_1, category = null, PAYEE, DATE, isParent = true)
      transactions.insert("c1", ON_1, CATEGORY, PAYEE, DATE, parent = "p")
      transactions.insert("c2", ON_1, "other", PAYEE, DATE, parent = "p")

      // then
      assertThat(transactions.filterIds(RowBounds(categories = setOf(CategoryId(CATEGORY)))))
        .containsExactlyInAnyOrder("p", "c1")
    }

  @Test
  fun `Filter row date bounds are inclusive`() = runDaoTest { transactions ->
    // given
    val day2 = LocalDate(2026, 1, 2)
    val day3 = LocalDate(2026, 1, 3)
    transactions.insert("t1", ON_1, CATEGORY, PAYEE, DATE)
    transactions.insert("t2", ON_1, CATEGORY, PAYEE, day2)
    transactions.insert("t3", ON_1, CATEGORY, PAYEE, day3)

    // then
    assertThat(transactions.filterIds(RowBounds(from = day2, to = day2))).containsExactly("t2")
    assertThat(transactions.filterIds(RowBounds(from = DATE, to = day2)))
      .containsExactlyInAnyOrder("t1", "t2")
    assertThat(transactions.filterIds(RowBounds(from = day2))).containsExactlyInAnyOrder("t2", "t3")
  }

  private suspend fun TransactionDao.filterIds(bounds: RowBounds): List<String> =
    getFilterRows(bounds = bounds).map { it.id.toString() }

  private fun notes(
    id: String,
    notes: String?,
    parent: String? = null,
    parentNotes: String? = null,
  ) = TransactionNotes(TransactionId(id), notes, parent?.let(::TransactionId), parentNotes)

  private suspend fun BudgetDatabase.insertSchedule(id: String, date: String) {
    val conditions =
      Json.decodeFromString(
        ListSerializer(Condition.serializer()),
        """[{"op":"isapprox","field":"date","value":$date,"type":"date"}]""",
      )
    insertRule(id = "rule-$id", conditions = conditions)
    insertScheduleJsonPaths(scheduleId = id, payee = 0, account = 0, amount = 0, date = 0)
    insertSchedule(
      id = id,
      ruleId = "rule-$id",
      completed = false,
      postsTransaction = true,
      tombstone = false,
      name = id,
    )
  }

  private fun splitError(difference: Long) = buildJsonObject {
    put("type", "SplitTransactionError")
    put("version", 1)
    put("difference", difference)
  }

  private suspend fun TransactionDao.uncategorisedIds(): List<String> =
    getUncategorisedPaged(account = null, limit = 10, offset = 0).map { it.id.toString() }

  private suspend fun BudgetDatabase.insertCopy(
    transactions: TransactionDao,
    id: String,
    copyOf: String,
    change: (Transactions) -> Transactions,
  ) {
    val row = requireNotNull(transactions.row(TransactionId(copyOf)))
    transactionsQueries.withoutResult { insert(change(row.copy(id = TransactionId(id)))) }
  }

  private fun runDaoTest(action: suspend BudgetDatabase.(TransactionDao) -> Unit) =
    runDriverTest { driver, _ ->
      this@TransactionDaoTest.driver = driver
      insertAccounts(
        buildAccount(id = AccountId(ON_1)),
        buildAccount(id = AccountId(ON_2), name = "Savings"),
        buildAccount(id = AccountId(OFF), name = "Mortgage", offBudget = true),
      )
      PayeeDao(this).insert(PayeeId(PAYEE), "Payee")
      insertTransferPayee(TRANSFER_TO_ON_1, ON_1)
      insertTransferPayee(TRANSFER_TO_ON_2, ON_2)
      insertTransferPayee(TRANSFER_TO_OFF, OFF)
      CategoryDao(this).insert(CategoryId(CATEGORY), "Category")
      insertDeletedCategory(DELETED_CATEGORY)
      action(TransactionDao(this))
    }

  private suspend fun BudgetDatabase.insertDeletedCategory(id: String) {
    categoriesQueries.withoutResult {
      insert(
        Categories(
          id = CategoryId(id),
          name = "Deleted",
          is_income = false,
          cat_group = null,
          sort_order = null,
          tombstone = true,
          hidden = false,
          goal_def = null,
          template_settings = null,
          cleanup_def = null,
        ),
      )
    }
    categoryMappingQueries.withoutResult {
      insert(id = CategoryId(id), transferId = CategoryId(id))
    }
  }

  private suspend fun BudgetDatabase.insertTransferPayee(id: String, account: String) {
    payeesQueries.withoutResult {
      insert(
        id = PayeeId(id),
        name = null,
        category = null,
        tombstone = false,
        transfer_acct = AccountId(account),
        favorite = false,
        learn_categories = null,
      )
    }
    payeeMappingQueries.withoutResult { insert(id = PayeeId(id), targetId = PayeeId(id)) }
  }

  private fun Assert<List<TransactionId>>.isSameRowsAs(page: TransactionPage) = transform {
    it.toSet()
  }
    .isEqualTo(page.rows.map { it.id }.toSet())

  private companion object {
    val DATE = LocalDate(2026, 1, 1)
    const val ON_1 = "on1"
    const val ON_2 = "on2"
    const val OFF = "off"
    const val CLOSED = "closed"
    const val DELETED_ACCOUNT = "deleted-account"
    const val PAYEE = "payee"
    const val CATEGORY = "category"
    const val DELETED_CATEGORY = "deleted-category"
    const val TRANSFER_TO_ON_1 = "transfer-on1"
    const val TRANSFER_TO_ON_2 = "transfer-on2"
    const val TRANSFER_TO_OFF = "transfer-off"
    const val RECURRING_DATE = """{"start":"2026-01-01","frequency":"weekly","interval":1}"""
    const val ONCE_DATE = """"2026-01-01""""
  }
}

package aktual.budget.transactions.domain

import aktual.budget.db.Transactions
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.PayeeId
import aktual.budget.model.TransactionId
import aktual.test.TestCalendar
import assertk.all
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.datetime.LocalDate

// The first three are packages/loot-core/src/server/transactions/transfer.test.ts
internal class TransfersTest {
  @Test
  fun `Transfers are properly inserted, updated and deleted`() = runWriterTest {
    val payees = prepareDatabase()
    val ordinary = writer.write { insertPayee("Non-transfer") }
    insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = ordinary))
    assertThat(syncCalls).hasSize(5)

    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val other = otherSide(id)
    assertThat(row(other)).all {
      prop(Transactions::acct).isEqualTo(TWO)
      prop(Transactions::amount).isEqualTo(Amount(-5000))
      prop(Transactions::description).isEqualTo(payees.one)
      prop(Transactions::date).isEqualTo(DATE)
      prop(Transactions::notes).isNull()
      prop(Transactions::category).isNull()
      prop(Transactions::cleared).isNotNull().isFalse()
      prop(Transactions::transferred_id).isEqualTo(id)
    }

    // The other side takes the notes, and keeps its date
    update(TransactionUpdate(id, date = LocalDate(2017, 1, 5), notes = Patch.To("This is a note")))
    assertThat(row(other)).all {
      prop(Transactions::notes).isEqualTo("This is a note")
      prop(Transactions::date).isEqualTo(DATE)
      prop(Transactions::amount).isEqualTo(Amount(-5000))
    }

    update(TransactionUpdate(id, payee = Patch.To(payees.three)))
    assertThat(otherSide(id)).isEqualTo(other)
    assertThat(row(other)).all {
      prop(Transactions::acct).isEqualTo(THREE)
      prop(Transactions::description).isEqualTo(payees.one)
    }

    val notTransferred = writer.write { insertPayee("Not transferred anymore") }
    update(TransactionUpdate(id, payee = Patch.To(notTransferred)))
    assertThat(row(id).transferred_id).isNull()
    assertThat(row(other).tombstone).isNotNull().isTrue()

    // Re-transfer it
    update(TransactionUpdate(id, payee = Patch.To(payees.two)))
    val second = otherSide(id)
    assertThat(second).isNotEqualTo(other)
    assertThat(row(second)).all {
      prop(Transactions::acct).isEqualTo(TWO)
      prop(Transactions::notes).isEqualTo("This is a note")
      prop(Transactions::date).isEqualTo(LocalDate(2017, 1, 5))
      prop(Transactions::tombstone).isNotNull().isFalse()
    }

    writer.write(runTransfers = true) { delete(id) }
    assertThat(row(id).tombstone).isNotNull().isTrue()
    assertThat(row(second).tombstone).isNotNull().isTrue()
  }

  @Test
  fun `Transfers are properly de-categorized`() = runWriterTest {
    val payees = prepareDatabase()
    val ordinary = writer.write { insertPayee("Non-transfer") }
    val transaction =
      NewTransaction(
        account = ONE,
        date = DATE,
        amount = Amount(5000),
        payee = ordinary,
        category = CATEGORY,
      )
    val id = insert(transaction)

    // Money leaving the budget keeps its category
    update(TransactionUpdate(id, payee = Patch.To(payees.three), notes = Patch.To("hi")))
    assertThat(row(id).category).isEqualTo(CATEGORY)
    assertThat(row(otherSide(id)).category).isNull()

    update(TransactionUpdate(id, payee = Patch.To(payees.two)))
    assertThat(row(id).category).isNull()
    assertThat(row(otherSide(id))).all {
      prop(Transactions::acct).isEqualTo(TWO)
      prop(Transactions::category).isNull()
    }
  }

  @Test
  fun `Split transfers are retained on child transactions`() = runWriterTest {
    val payees = prepareDatabase()
    val parent =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val parentOther = otherSide(parent)

    // A split parent drops its transfer
    update(TransactionUpdate(parent, isParent = true))
    assertThat(row(parent).transferred_id).isNull()
    assertThat(row(parentOther).tombstone).isNotNull().isTrue()

    val part =
      NewTransaction(
        account = ONE,
        date = DATE,
        amount = Amount(2000),
        payee = payees.one,
        parentId = parent,
      )
    val child = insert(part)
    val childOther = otherSide(child)
    assertThat(childOther).isNotEqualTo(parentOther)
    assertThat(row(child).description).isEqualTo(payees.one)
    assertThat(row(childOther)).all {
      prop(Transactions::acct).isEqualTo(ONE)
      prop(Transactions::amount).isEqualTo(Amount(-2000))
    }
    assertThat(row(parent).transferred_id).isNull()
  }

  @Test
  fun `A new split parent with a transfer payee makes no transfer`() = runWriterTest {
    val payees = prepareDatabase()
    val before = syncCalls.size

    val parent =
      insert(NewTransaction(account = ONE, date = DATE, payee = payees.two, isParent = true))

    assertThat(row(parent).transferred_id).isNull()
    assertThat(syncCalls).hasSize(before + 1)
  }

  @Test
  fun `Transfers aren't run unless asked for`() = runWriterTest {
    val payees = prepareDatabase()
    val before = syncCalls.size

    val id = writer.write {
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    }

    assertThat(row(id).transferred_id).isNull()
    assertThat(syncCalls).hasSize(before + 1)
  }

  @Test
  fun `The other side follows the amount and the account`() = runWriterTest {
    val payees = prepareDatabase()
    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val other = otherSide(id)

    update(TransactionUpdate(id, amount = Amount(-1234)))
    assertThat(row(other).amount).isEqualTo(Amount(1234))

    // Its payee is the account this side is in
    update(TransactionUpdate(id, account = THREE))
    assertThat(row(other)).all {
      prop(Transactions::acct).isEqualTo(TWO)
      prop(Transactions::description).isEqualTo(payees.three)
    }
  }

  @Test
  fun `The other side follows the date when asked to`() = runWriterTest {
    val payees = prepareDatabase()
    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val moved = LocalDate(2017, 2, 1)

    writer.write(runTransfers = true, syncTransferDates = true) {
      update(TransactionUpdate(id, date = moved))
    }

    assertThat(row(otherSide(id)).date).isEqualTo(moved)
  }

  @Test
  fun `A split part on the other side moves its whole split`() = runWriterTest {
    val payees = prepareDatabase()
    val parent = insert(NewTransaction(account = TWO, date = DATE, isParent = true))
    val part =
      insert(NewTransaction(account = TWO, date = DATE, payee = payees.one, parentId = parent))
    val sibling = insert(NewTransaction(account = TWO, date = DATE, parentId = parent))
    val id = otherSide(part)
    val moved = LocalDate(2017, 2, 1)

    writer.write(runTransfers = true, syncTransferDates = true) {
      update(TransactionUpdate(id, date = moved))
    }

    assertThat(row(part).date).isEqualTo(moved)
    assertThat(row(parent).date).isEqualTo(moved)
    assertThat(row(sibling).date).isEqualTo(moved)
  }

  @Test
  fun `Nothing is written to the other side when it already matches`() = runWriterTest {
    val payees = prepareDatabase()
    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val before = syncCalls.size

    update(TransactionUpdate(id, cleared = false, date = LocalDate(2017, 2, 1)))

    assertThat(syncCalls).hasSize(before + 1)
  }

  @Test
  fun `Deleting the other side of a split part leaves the part in its split`() = runWriterTest {
    val payees = prepareDatabase()
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val part =
      NewTransaction(
        account = ONE,
        date = DATE,
        amount = Amount(2000),
        payee = payees.two,
        parentId = parent,
      )
    val child = insert(part)
    val other = otherSide(child)

    writer.write(runTransfers = true) { delete(other) }

    assertThat(row(other).tombstone).isNotNull().isTrue()
    assertThat(row(child)).all {
      prop(Transactions::tombstone).isNotNull().isFalse()
      prop(Transactions::transferred_id).isNull()
      prop(Transactions::description).isNull()
      prop(Transactions::parent_id).isEqualTo(parent)
    }
  }

  @Test
  fun `Deleting a split deletes the other side of its parts`() = runWriterTest {
    val payees = prepareDatabase()
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val child =
      insert(NewTransaction(account = ONE, date = DATE, payee = payees.two, parentId = parent))
    val other = otherSide(child)

    writer.write(runTransfers = true) { delete(parent) }

    assertThat(row(child).tombstone).isNotNull().isTrue()
    assertThat(row(other).tombstone).isNotNull().isTrue()
  }

  @Test
  fun `Both sides can be deleted together`() = runWriterTest {
    val payees = prepareDatabase()
    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val other = otherSide(id)

    writer.write(runTransfers = true) { delete(listOf(id, other)) }

    assertThat(row(id).tombstone).isNotNull().isTrue()
    assertThat(row(other).tombstone).isNotNull().isTrue()
  }

  @Test
  fun `A transfer between off budget accounts has no category`() = runWriterTest {
    val payees = prepareDatabase()
    insertAccount(FOUR, offBudget = true)
    val toFour = writer.write { insertPayee(name = "", transferAccount = FOUR) }

    val id = insert(NewTransaction(account = THREE, date = DATE, payee = toFour))

    assertThat(row(otherSide(id))).all {
      prop(Transactions::acct).isEqualTo(FOUR)
      prop(Transactions::description).isEqualTo(payees.three)
      prop(Transactions::category).isNull()
    }
  }

  @Test
  fun `A reconciled other side is reported when loading`() = runWriterTest {
    val payees = prepareDatabase()
    val loader = TransactionLoaderImpl(transactionDao, TestCalendar(DATE))
    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    assertThat(loader.load(id)).isNotNull().prop(LoadedTransaction::hasReconciledTransfer).isFalse()

    val other = otherSide(id)
    writer.write { update(TransactionUpdate(other, reconciled = true)) }

    assertThat(loader.load(id)).isNotNull().prop(LoadedTransaction::hasReconciledTransfer).isTrue()
  }

  @Test
  fun `A reconciled other side of a split's part is reported on the split`() = runWriterTest {
    val payees = prepareDatabase()
    val loader = TransactionLoaderImpl(transactionDao, TestCalendar(DATE))
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val child =
      insert(NewTransaction(account = ONE, date = DATE, payee = payees.two, parentId = parent))
    writer.write { update(TransactionUpdate(otherSide(child), reconciled = true)) }

    assertThat(loader.load(parent))
      .isNotNull()
      .prop(LoadedTransaction::hasReconciledTransfer)
      .isTrue()
  }

  @Test
  fun `Deleting an account keeps the other side of its transfers`() = runWriterTest {
    val payees = prepareDatabase()
    val transfer =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))
    val other = otherSide(transfer)
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val child = insert(NewTransaction(account = ONE, date = DATE, parentId = parent))
    val elsewhere = insert(NewTransaction(account = TWO, date = DATE, amount = Amount(100)))

    writer.write { deleteAccount(ONE) }

    for (id in listOf(transfer, parent, child)) assertThat(row(id).tombstone).isNotNull().isTrue()
    assertThat(row(other)).all {
      prop(Transactions::tombstone).isNotNull().isFalse()
      prop(Transactions::transferred_id).isNull()
      prop(Transactions::description).isNull()
    }
    assertThat(row(elsewhere).tombstone).isNotNull().isFalse()
    assertThat(accountDao[ONE]?.tombstone).isNotNull().isTrue()
    assertThat(payeeDao[payees.one]?.tombstone).isNotNull().isTrue()
    assertThat(payeeDao[payees.two]?.tombstone).isNotNull().isFalse()
  }

  @Test
  fun `Undoing a delete restores an ordinary transaction`() = runWriterTest {
    prepareDatabase()
    val id = insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000)))

    assertUndoRestores(deleted = id, listOf(id))
  }

  @Test
  fun `Undoing a delete restores both sides of a transfer`() = runWriterTest {
    val payees = prepareDatabase()
    val id =
      insert(NewTransaction(account = ONE, date = DATE, amount = Amount(5000), payee = payees.two))

    assertUndoRestores(deleted = id, listOf(id, otherSide(id)))
  }

  @Test
  fun `Undoing a delete restores a split and its parts' transfers`() = runWriterTest {
    val payees = prepareDatabase()
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val transfer =
      insert(NewTransaction(account = ONE, date = DATE, payee = payees.two, parentId = parent))
    val part = insert(NewTransaction(account = ONE, date = DATE, parentId = parent))

    assertUndoRestores(deleted = parent, listOf(parent, transfer, part, otherSide(transfer)))
  }

  @Test
  fun `Undoing a delete links the other side of a split part again`() = runWriterTest {
    val payees = prepareDatabase()
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val part =
      insert(NewTransaction(account = ONE, date = DATE, payee = payees.two, parentId = parent))
    val other = otherSide(part)

    assertUndoRestores(deleted = other, listOf(parent, part, other))
  }

  @Test
  fun `Undoing a delete leaves parts that were already deleted`() = runWriterTest {
    prepareDatabase()
    val parent = insert(NewTransaction(account = ONE, date = DATE, isParent = true))
    val kept = insert(NewTransaction(account = ONE, date = DATE, parentId = parent))
    val gone = insert(NewTransaction(account = ONE, date = DATE, parentId = parent))
    writer.write { delete(gone) }

    assertUndoRestores(deleted = parent, listOf(parent, kept, gone))
  }

  private suspend fun WriterTestScope.assertUndoRestores(
    deleted: TransactionId,
    ids: List<TransactionId>,
  ) {
    val before = ids.map { row(it) }

    val undo = writer.delete(deleted)
    assertThat(row(deleted).tombstone).isNotNull().isTrue()

    writer.undo(undo)
    assertThat(ids.map { row(it) }).isEqualTo(before)
  }

  private data class TransferPayees(val one: PayeeId, val two: PayeeId, val three: PayeeId)

  // Two on budget accounts and an off budget one, each with its transfer payee
  private suspend fun WriterTestScope.prepareDatabase(): TransferPayees {
    insertCategory(CATEGORY, name = "cat1")
    insertAccount(ONE)
    insertAccount(TWO)
    insertAccount(THREE, offBudget = true)
    return TransferPayees(
      one = writer.write { insertPayee(name = "", transferAccount = ONE) },
      two = writer.write { insertPayee(name = "", transferAccount = TWO) },
      three = writer.write { insertPayee(name = "", transferAccount = THREE) },
    )
  }

  private suspend fun WriterTestScope.insert(transaction: NewTransaction): TransactionId =
    writer.write(runTransfers = true) { insert(transaction) }

  private suspend fun WriterTestScope.update(update: TransactionUpdate) =
    writer.write(runTransfers = true) { update(update) }

  private suspend fun WriterTestScope.row(id: TransactionId): Transactions =
    checkNotNull(transactionDao.row(id)) { "No transaction $id" }

  private suspend fun WriterTestScope.otherSide(id: TransactionId): TransactionId =
    checkNotNull(row(id).transferred_id) { "$id isn't a transfer" }

  private companion object {
    val ONE = AccountId("one")
    val TWO = AccountId("two")
    val THREE = AccountId("three")
    val FOUR = AccountId("four")
    val CATEGORY = CategoryId("1")
    val DATE = LocalDate(2017, 1, 1)
  }
}

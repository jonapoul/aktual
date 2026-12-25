package aktual.budget.db.dao

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.GetFilterRows
import aktual.budget.db.GetListOrderOfIds
import aktual.budget.db.GetSortRows
import aktual.budget.db.NotesContainingHash
import aktual.budget.db.Transactions
import aktual.budget.db.withResult
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountGroup
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.PayeeId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import androidx.compose.runtime.Immutable
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import dev.zacsweers.metro.Inject
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

// parent is set on split children only
private fun <T> Set<T>.joinIds(value: (T) -> String) =
  joinToString(separator = ",", prefix = ",", postfix = ",", transform = value)

// What getFilterRows keeps, where a null set or date keeps everything
data class RowBounds(
  val from: LocalDate? = null,
  val to: LocalDate? = null,
  val accounts: Set<AccountId>? = null,
  val categories: Set<CategoryId>? = null,
  val payees: Set<PayeeId>? = null,
)

data class TransactionNotes(
  val id: TransactionId,
  val notes: String?,
  val parent: TransactionId?,
  val parentNotes: String? = null,
)

data class TransactionRow(
  val id: TransactionId,
  val date: LocalDate,
  val accountName: String?,
  val payeeName: String?,
  val transferAccountName: String?,
  val notes: String?,
  val categoryName: String?,
  val amount: Long,
  val isParent: Boolean,
  val isChild: Boolean?,
  val needsCategory: Boolean,
  val offBudget: Boolean,
  val isTransfer: Boolean,
  // What a split parent's amount has over the sum of its parts, if they don't add up
  val splitDifference: Long? = null,
  // Null when not from a schedule
  val scheduleRecurring: Boolean? = null,
  val cleared: Boolean = true,
  val reconciled: Boolean = false,
)

// What a list can be sorted by. parent is set on split children only
data class TransactionSortRow(
  val id: TransactionId,
  val date: LocalDate,
  val accountName: String?,
  val payeeName: String?,
  val transferAccountName: String?,
  val notes: String?,
  val categoryName: String?,
  val amount: Long,
  val isParent: Boolean,
  val parent: TransactionId?,
  val cleared: Boolean,
  val reconciled: Boolean,
)

// One transaction as its detail screen shows it. parent is set on split children only
data class TransactionDetail(
  val row: TransactionRow,
  val cleared: Boolean,
  val reconciled: Boolean,
  val parent: TransactionId?,
  val account: AccountId?,
  val payee: PayeeId?,
  val category: CategoryId?,
  val schedule: ScheduleId? = null,
)

// What a split child's editor needs on top of its row
data class ChildFields(val payee: PayeeId?, val category: CategoryId?, val sortOrder: Long?)

// One page of the list, with the balance after each of its rows. top is the balance after its first
// row, or after the row it would start at if it's empty
data class TransactionPage(val rows: List<TransactionRow>, val balances: List<Long>, val top: Long)

// A balance carried from a neighbouring page, so a page's needn't be summed from the table again
@Immutable
sealed interface KnownBalance {
  // After the page's first row, for the page below another
  data class Top(val balance: Long) : KnownBalance

  // After the row just below the page, for the page above another
  data class Below(val balance: Long) : KnownBalance
}

// An account's totals of its cleared and uncleared transactions
// toLock counts the cleared transactions that aren't locked yet
@Immutable data class ClearedBalances(val cleared: Long, val uncleared: Long, val toLock: Long)

@Suppress("TooManyFunctions") // One per query the transaction screens and writer need
@Inject
class TransactionDao(database: BudgetDatabase) {
  private val queries = database.transactionsQueries

  suspend fun getPaged(limit: Long, offset: Long, known: KnownBalance? = null): TransactionPage =
    queries.withResult {
      val rows = getPaged(limit, offset, ::transactionRow).awaitAsList()
      pageOf(rows, topBalance = known.top(rows) ?: balanceFromOffset(offset).awaitAsOne())
    }

  // Hiding reconciled rows leaves gaps in the page, so each row's balance is looked up instead of
  // walked down from the first, and known is ignored
  suspend fun getByAccountPaged(
    account: AccountId,
    limit: Long,
    offset: Long,
    hideReconciled: Boolean = false,
    known: KnownBalance? = null,
  ): TransactionPage = queries.withResult {
    val rows =
      getByAccountPaged(account, hideReconciled.toLong(), limit, offset, ::transactionRow)
        .awaitAsList()
    if (hideReconciled) {
      val balances =
        rows
          .chunked(MAX_BIND_ARGS)
          .flatMap { chunk -> balancesAfterByAccount(account, chunk.map { it.id }).awaitAsList() }
          .associate { it.id to it.balance }
      val pageBalances = rows.map { balances[it.id] ?: 0L }
      TransactionPage(rows, pageBalances, top = pageBalances.firstOrNull() ?: 0L)
    } else {
      val top = known.top(rows) ?: balanceFromOffsetByAccount(account, offset).awaitAsOne()
      pageOf(rows, topBalance = top)
    }
  }

  suspend fun getByGroupPaged(
    group: AccountGroup,
    limit: Long,
    offset: Long,
    known: KnownBalance? = null,
  ): TransactionPage = queries.withResult {
    val closed = group == Closed
    val offBudget = group.offBudget
    val rows = getByGroupPaged(closed, offBudget, limit, offset, ::transactionRow).awaitAsList()
    val top = known.top(rows) ?: balanceFromOffsetByGroup(closed, offBudget, offset).awaitAsOne()
    pageOf(rows, topBalance = top)
  }

  // Uncategorised transactions are a subset of their accounts, so the page has no balance
  suspend fun getUncategorisedPaged(
    account: AccountId?,
    limit: Long,
    offset: Long,
  ): List<TransactionRow> = queries.withResult {
    getUncategorisedPaged(account, limit, offset, ::transactionRow).awaitAsList()
  }

  suspend fun getRecent(limit: Long): List<TransactionRow> = queries.withResult {
    getRecent(limit, ::transactionRow).awaitAsList()
  }

  // A category's transactions are a subset of their accounts, so the page has no balance
  suspend fun getByCategoryPaged(
    category: CategoryId,
    dates: ClosedRange<LocalDate>,
    account: AccountId?,
    limit: Long,
    offset: Long,
  ): List<TransactionRow> = queries.withResult {
    getByCategoryPaged(
        category = category,
        fromDate = dates.start,
        toDate = dates.endInclusive,
        account = account,
        limit = limit,
        offset = offset,
        mapper = ::transactionRow,
      )
      .awaitAsList()
  }

  fun observeUncategorisedCount(): Flow<Long> =
    queries.countUncategorised().asFlow().map { it.awaitAsOne() }.distinctUntilChanged()

  fun observeNewImportedCounts(): Flow<Map<AccountId, Int>> =
    queries
      .countNewImported()
      .asFlow()
      .map { query ->
        query.awaitAsList().associate { row -> requireNotNull(row.account) to row.count.toInt() }
      }
      .distinctUntilChanged()

  suspend fun oldestImportedSortOrder(ids: List<TransactionId>): Double? = queries.withResult {
    ids
      .chunked(MAX_BIND_ARGS)
      .mapNotNull { chunk -> oldestImportedSortOrder(chunk).awaitAsOne().oldest }
      .minOrNull()
  }

  // Current balance of every transaction, or of one account's
  fun observeBalance(account: AccountId? = null): Flow<Long> {
    val query =
      if (account == null) {
        queries.balanceFromOffset(offset = 0)
      } else {
        queries.balanceFromOffsetByAccount(account, offset = 0)
      }
    return query.asFlow().map { it.awaitAsOne() }.distinctUntilChanged()
  }

  fun observeBalance(group: AccountGroup): Flow<Long> =
    queries
      .balanceFromOffsetByGroup(group == Closed, group.offBudget, offset = 0)
      .asFlow()
      .map { it.awaitAsOne() }
      .distinctUntilChanged()

  fun observeClearedBalances(account: AccountId): Flow<ClearedBalances> =
    queries
      .clearedBalancesByAccount(account) { cleared, uncleared, toLock ->
        ClearedBalances(cleared, uncleared, toLock)
      }
      .asFlow()
      .map { it.awaitAsOne() }
      .distinctUntilChanged()

  suspend fun clearedBalance(account: AccountId): Long = queries.withResult {
    clearedBalancesByAccount(account).awaitAsOne().cleared
  }

  // Rows come back in the order of the given IDs
  suspend fun getByIds(ids: List<TransactionId>): List<TransactionRow> = queries.withResult {
    val rows = getByIds(ids, ::transactionRow).awaitAsList().associateBy { it.id }
    ids.mapNotNull(rows::get)
  }

  suspend fun detail(id: TransactionId): TransactionDetail? = queries.withResult {
    getDetail(id, ::transactionDetail).awaitAsOneOrNull()
  }

  // The account's balance after this transaction, as the list's running balance shows it
  suspend fun balanceAfter(id: TransactionId): Long = queries.withResult {
    balanceAfter(id).awaitAsOne()
  }

  // The account's balance before this transaction, if it were moved to this account and date
  suspend fun balanceBeforeAt(id: TransactionId, account: AccountId, date: LocalDate): Long =
    queries.withResult {
      balanceBeforeAt(id, account, date).awaitAsOne()
    }

  // The account's balance at the end of this date, without one of its transactions
  suspend fun balanceUpTo(account: AccountId, date: LocalDate, except: TransactionId?): Long =
    queries.withResult {
      balanceUpTo(account, except, date).awaitAsOne()
    }

  suspend fun getIdsAndNotes(): List<TransactionNotes> = queries.withResult {
    getIdsAndNotes(::transactionNotes).awaitAsList()
  }

  suspend fun getIdsAndNotesByAccount(account: AccountId): List<TransactionNotes> =
    queries.withResult {
      getIdsAndNotesByAccount(account, ::transactionNotes).awaitAsList()
    }

  suspend fun getIdsAndNotesByGroup(group: AccountGroup): List<TransactionNotes> =
    queries.withResult {
      getIdsAndNotesByGroup(group == Closed, group.offBudget, ::transactionNotes).awaitAsList()
    }

  // The rows the paged queries would return, in no particular order. A null account and group cover
  // every account
  suspend fun getListIds(
    account: AccountId? = null,
    group: AccountGroup? = null,
    hideReconciled: Boolean = false,
  ): List<TransactionId> = queries.withResult {
    getListIds(
        account = account,
        closed = group?.let { it == Closed },
        offBudget = group?.offBudget,
        hideReconciled = hideReconciled.toLong(),
      )
      .awaitAsList()
  }

  suspend fun getUncategorisedIdsAndNotes(account: AccountId?): List<TransactionNotes> =
    queries.withResult {
      getUncategorisedIdsAndNotes(account, ::transactionNotes).awaitAsList()
    }

  // A null account and group cover every account. Reports keep deleted names, as their totals do.
  // text and cents narrow the rows to those a search could match, see the query
  suspend fun getFilterRows(
    account: AccountId? = null,
    group: AccountGroup? = null,
    skipDeleted: Boolean = true,
    text: String? = null,
    cents: Long? = null,
    bounds: RowBounds = RowBounds(),
  ): List<GetFilterRows> = queries.withResult {
    getFilterRows(
        categories = bounds.categories?.joinIds { it.value },
        payees = bounds.payees?.joinIds { it.value },
        accounts = bounds.accounts?.joinIds { it.value },
        fromDate = bounds.from,
        toDate = bounds.to,
        pattern = text?.likePattern(),
        cents = cents,
        whole = cents?.takeIf { it % CENTS == 0L }?.div(CENTS),
        skipDeleted = skipDeleted.toLong(),
        account = account,
        closed = group?.let { it == Closed },
        offBudget = group?.offBudget,
      )
      .awaitAsList()
  }

  suspend fun getIdsBySchedule(schedule: ScheduleId): List<TransactionId> = queries.withResult {
    getIdsBySchedule(schedule).awaitAsList()
  }

  // The live ones of these, in list order, as getIdsBySchedule
  suspend fun sortIds(ids: Collection<TransactionId>): List<TransactionId> = queries.withResult {
    val rows =
      ids.toSet().chunked(MAX_BIND_ARGS).flatMap { chunk ->
        getListOrderOfIds(chunk).awaitAsList()
      }
    rows
      .sortedWith(
        compareByDescending<GetListOrderOfIds> { it.date }
          .thenBy { it.starting_balance_flag }
          .thenByDescending { it.sort_order }
          .thenBy { it.id.value },
      )
      .map { it.id }
  }

  // The live ones of these, in list order
  suspend fun getSortRows(ids: Collection<TransactionId>): List<TransactionSortRow> =
    queries.withResult {
      val rows =
        ids.toSet().chunked(MAX_BIND_ARGS).flatMap { chunk -> getSortRows(chunk).awaitAsList() }
      rows
        .sortedWith(
          compareByDescending<GetSortRows> { it.date }
            .thenBy { it.starting_balance_flag }
            .thenByDescending { it.sort_order }
            .thenBy { it.id.value },
        )
        .map(::transactionSortRow)
    }

  // The sum of these transactions. A split part listed along with its parent isn't counted twice
  suspend fun sumAmounts(ids: Collection<TransactionId>): Long = queries.withResult {
    val unique = ids.toSet()
    unique.chunked(MAX_BIND_ARGS).sumOf { chunk ->
      getAmounts(chunk)
        .awaitAsList()
        .filterNot { it.isChild == true && it.parentId in unique }
        .sumOf { it.amount }
    }
  }

  suspend fun getIdsAndNotesByCategory(
    category: CategoryId,
    dates: ClosedRange<LocalDate>,
    account: AccountId?,
  ): List<TransactionNotes> = queries.withResult {
    getIdsAndNotesByCategory(
        category = category,
        fromDate = dates.start,
        toDate = dates.endInclusive,
        account = account,
        mapper = ::transactionNotes,
      )
      .awaitAsList()
  }

  suspend fun getNotesContainingHash(): List<String> = queries.withResult {
    notesContainingHash().awaitAsList().mapNotNull(NotesContainingHash::notes)
  }

  suspend fun row(id: TransactionId): Transactions? = queries.withResult {
    getRowById(id).awaitAsOneOrNull()
  }

  // Each live transaction in the account, split parts included, with the other side of its transfer
  suspend fun accountTransfers(account: AccountId): Map<TransactionId, TransactionId?> =
    queries.withResult {
      getAccountTransfers(account).awaitAsList().associate { it.id to it.transferred_id }
    }

  suspend fun unreconciledClearedIds(account: AccountId): List<TransactionId> = queries.withResult {
    getUnreconciledClearedIds(account).awaitAsList()
  }

  // Every child of these split parents, deleted or not, as upstream's idsWithChildren()
  suspend fun childIds(parents: Collection<TransactionId>): List<TransactionId> =
    queries.withResult {
      parents.chunked(MAX_BIND_ARGS).flatMap { chunk -> getChildIds(chunk).awaitAsList() }
    }

  // The live children of these split parents, each parent's in the order they were entered
  suspend fun childrenOf(
    parents: Collection<TransactionId>,
  ): Map<TransactionId, List<TransactionRow>> = queries.withResult {
    parents
      .chunked(MAX_BIND_ARGS)
      .flatMap { chunk -> getChildrenOf(chunk, ::childRow).awaitAsList() }
      .groupBy({ it.first }, { it.second })
  }

  suspend fun childFields(parent: TransactionId): Map<TransactionId, ChildFields> =
    queries.withResult {
      getChildFields(parent).awaitAsList().associate { child ->
        child.id to ChildFields(child.payee, child.category, child.sortOrder?.toLong())
      }
    }

  suspend fun hasReconciledTransfer(id: TransactionId): Boolean = queries.withResult {
    hasReconciledTransfer(id).awaitAsOne()
  }

  // Emits whenever a table behind the transactions view is written to
  fun observeChanges(): Flow<Unit> = queries.getIdsCount().asFlow().map {}

  suspend fun insert(
    id: String,
    account: String,
    category: String?,
    payee: String,
    date: LocalDate,
    notes: String? = null,
    amount: Double = 0.0,
    isParent: Boolean = false,
    parent: String? = null,
    schedule: String? = null,
    error: JsonObject? = null,
    transferId: String? = null,
  ) = queries.withoutResult {
    insert(
      Transactions(
        id = TransactionId(id),
        isParent = isParent,
        isChild = parent != null,
        acct = AccountId(account),
        category = category?.let(::CategoryId),
        amount = Amount(amount),
        description = PayeeId(payee),
        notes = notes,
        date = date,
        financial_id = null,
        type = null,
        location = null,
        error = error,
        imported_description = null,
        starting_balance_flag = null,
        transferred_id = transferId?.let(::TransactionId),
        sort_order = date.toEpochDays().days.inWholeMilliseconds.toDouble(),
        tombstone = false,
        cleared = null,
        pending = null,
        parent_id = parent?.let(::TransactionId),
        schedule = schedule?.let(::ScheduleId),
        reconciled = null,
        raw_synced_data = null,
      ),
    )
  }
}

// Walks down the page from the balance after its first row
private fun pageOf(rows: List<TransactionRow>, topBalance: Long): TransactionPage {
  var balance = topBalance
  return TransactionPage(
    rows,
    rows.map { row -> balance.also { balance -= row.amount } },
    topBalance,
  )
}

private fun KnownBalance?.top(rows: List<TransactionRow>): Long? =
  when (this) {
    is Top -> balance
    is Below -> balance + rows.sumOf { it.amount }
    null -> null
  }

private fun Boolean.toLong() = if (this) 1L else 0L

@Suppress("LongParameterList")
private fun transactionRow(
  id: TransactionId,
  date: LocalDate,
  accountName: String?,
  payeeName: String?,
  transferAccountName: String?,
  notes: String?,
  categoryName: String?,
  amount: Long,
  isParent: Boolean?,
  isChild: Boolean?,
  error: JsonObject?,
  needsCategory: Long,
  offBudget: Long,
  isTransfer: Long,
  scheduleRecurring: Long?,
  cleared: Boolean?,
  reconciled: Boolean?,
) =
  TransactionRow(
    id = id,
    date = date,
    accountName = accountName,
    payeeName = payeeName,
    transferAccountName = transferAccountName,
    notes = notes,
    categoryName = categoryName,
    amount = amount,
    isParent = isParent == true,
    isChild = isChild,
    needsCategory = needsCategory != 0L,
    offBudget = offBudget != 0L,
    isTransfer = isTransfer != 0L,
    scheduleRecurring = scheduleRecurring?.let { it != 0L },
    splitDifference = error?.takeIf { isParent == true }?.splitDifference(),
    // Upstream's column defaults
    cleared = cleared != false,
    reconciled = reconciled == true,
  )

private fun transactionSortRow(row: GetSortRows) =
  TransactionSortRow(
    id = row.id,
    date = row.date,
    accountName = row.accountName,
    payeeName = row.payeeName,
    transferAccountName = row.transferAccountName,
    notes = row.notes,
    categoryName = row.categoryName,
    amount = row.amount,
    isParent = row.isParent == true,
    parent = row.parentId.takeIf { row.isChild == true },
    // Upstream's column defaults
    cleared = row.cleared != false,
    reconciled = row.reconciled == true,
  )

// The difference of upstream's SplitTransactionError, in
// packages/loot-core/src/shared/transactions.ts
private fun JsonObject.splitDifference(): Long? {
  val type = (get("type") as? JsonPrimitive)?.contentOrNull
  if (type != "SplitTransactionError") return null
  return (get("difference") as? JsonPrimitive)?.longOrNull?.takeIf { it != 0L }
}

@Suppress("LongParameterList")
private fun childRow(
  id: TransactionId,
  date: LocalDate,
  accountName: String?,
  payeeName: String?,
  transferAccountName: String?,
  notes: String?,
  categoryName: String?,
  amount: Long,
  isParent: Boolean?,
  isChild: Boolean?,
  error: JsonObject?,
  needsCategory: Long,
  offBudget: Long,
  isTransfer: Long,
  scheduleRecurring: Long?,
  cleared: Boolean?,
  reconciled: Boolean?,
  parentId: TransactionId?,
): Pair<TransactionId, TransactionRow> {
  val row =
    transactionRow(
      id,
      date,
      accountName,
      payeeName,
      transferAccountName,
      notes,
      categoryName,
      amount,
      isParent,
      isChild,
      error,
      needsCategory,
      offBudget,
      isTransfer,
      scheduleRecurring,
      cleared,
      reconciled,
    )
  return (parentId ?: error("Child $id has no parent")) to row
}

@Suppress("LongParameterList")
private fun transactionDetail(
  id: TransactionId,
  date: LocalDate,
  accountName: String?,
  payeeName: String?,
  transferAccountName: String?,
  notes: String?,
  categoryName: String?,
  amount: Long,
  isParent: Boolean?,
  isChild: Boolean?,
  error: JsonObject?,
  needsCategory: Long,
  offBudget: Long,
  isTransfer: Long,
  scheduleRecurring: Long?,
  cleared: Boolean?,
  reconciled: Boolean?,
  parentId: TransactionId?,
  accountId: AccountId?,
  payeeId: PayeeId?,
  categoryId: CategoryId?,
  scheduleId: ScheduleId?,
) =
  TransactionDetail(
    row =
      transactionRow(
        id,
        date,
        accountName,
        payeeName,
        transferAccountName,
        notes,
        categoryName,
        amount,
        isParent,
        isChild,
        error,
        needsCategory,
        offBudget,
        isTransfer,
        scheduleRecurring,
        cleared,
        reconciled,
      ),
    // Upstream's column defaults
    cleared = cleared != false,
    reconciled = reconciled == true,
    parent = parentId.takeIf { isChild == true },
    account = accountId,
    payee = payeeId,
    category = categoryId,
    schedule = scheduleId,
  )

// Null for closed accounts, which are grouped whichever budget they were in
private val AccountGroup.offBudget: Boolean?
  get() =
    when (this) {
      OnBudget -> false
      OffBudget -> true
      Closed -> null
    }

private fun transactionNotes(
  id: TransactionId,
  notes: String?,
  isChild: Boolean?,
  parentId: TransactionId?,
  parentNotes: String?,
) = TransactionNotes(id, notes, parent = parentId.takeIf { isChild == true }, parentNotes)

// Under SQLite's limit on bound parameters in one statement
private const val MAX_BIND_ARGS = 900

private const val CENTS = 100L
private const val ASCII_LIMIT = 128
private val LIKE_SPECIAL = Regex("""[\\%_]""")

// SQLite's LIKE only ignores case for ASCII, so other text isn't narrowed in SQL at all
private fun String.likePattern(): String? {
  if (isEmpty() || any { it.code >= ASCII_LIMIT }) return null
  return "%" + replace(LIKE_SPECIAL) { "\\" + it.value } + "%"
}

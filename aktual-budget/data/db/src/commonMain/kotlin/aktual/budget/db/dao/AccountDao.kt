package aktual.budget.db.dao

import aktual.budget.db.Accounts
import aktual.budget.db.BudgetDatabase
import aktual.budget.db.GetAllWithBalances
import aktual.budget.db.GetAllWithStatus
import aktual.budget.db.GetBankSyncAccounts
import aktual.budget.db.GetManageList
import aktual.budget.db.accounts.GetAllActive
import aktual.budget.db.withResult
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountGroupId
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSyncSource
import aktual.budget.model.Amount
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import dev.zacsweers.metro.Inject
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Inject
class AccountDao(database: BudgetDatabase) {
  private val queries = database.accountsQueries

  suspend fun insert(
    id: AccountId,
    accountId: String? = null,
    name: String? = null,
    officialName: String? = null,
    bank: Uuid? = null,
    offBudget: Boolean = false,
    accountSyncSource: AccountSyncSource? = null,
  ) = queries.withoutResult {
    insert(
      id = id,
      account_id = accountId,
      name = name,
      official_name = officialName,
      bank = bank,
      offbudget = offBudget,
      account_sync_source = accountSyncSource,
    )
  }

  suspend operator fun get(id: AccountId): Accounts? = queries.withResult {
    getById(id).awaitAsOneOrNull()
  }

  fun observe(id: AccountId): Flow<Accounts?> =
    queries.getById(id).asFlow().map { it.awaitAsOneOrNull() }.distinctUntilChanged()

  suspend fun name(id: AccountId): String = queries.withResult {
    getName(id).awaitAsOneOrNull()?.name ?: error("Required name for $id")
  }

  suspend fun names(ids: List<AccountId>): List<String> = queries.withResult {
    getNames(ids).awaitAsList().map { a -> a.name ?: error("Required name for $a") }
  }

  suspend fun getAllActive(): List<GetAllActive> = queries.withResult {
    getAllActive().awaitAsList()
  }

  fun observeAllActive(): Flow<List<GetAllActive>> =
    queries.getAllActive().asFlow().map { it.awaitAsList() }.distinctUntilChanged()

  // All non-tombstoned accounts, including closed ones
  suspend fun getAllWithStatus(): List<GetAllWithStatus> = queries.withResult {
    getAllWithStatus().awaitAsList()
  }

  // Open accounts with their bank's name, linked or not
  suspend fun getBankSyncAccounts(): List<GetBankSyncAccounts> = queries.withResult {
    getBankSyncAccounts().awaitAsList()
  }

  // Every non-tombstoned account with its current balance, re-emitted as transactions change
  fun observeAllWithBalances(): Flow<List<GetAllWithBalances>> =
    queries.getAllWithBalances().asFlow().map { it.awaitAsList() }.distinctUntilChanged()

  // Every non-deleted account with its effective group, balance, transaction count and whether it
  // has notes, re-emitted as accounts, groups, transactions or notes change
  fun observeManageList(): Flow<List<GetManageList>> =
    queries.getManageList().asFlow().map { it.awaitAsList() }.distinctUntilChanged()

  // Non-deleted accounts pointing at the group, closed ones included
  suspend fun idsInGroup(id: AccountGroupId): List<AccountId> = queries.withResult {
    getIdsInGroup(id).awaitAsList()
  }

  // The balance and number of live transactions, split parents counted but left out of the balance
  suspend fun properties(id: AccountId): AccountProperties = queries.withResult {
    val row = getProperties(id).awaitAsOne()
    AccountProperties(balance = Amount(row.balance ?: 0L), transactionCount = row.count)
  }

  // The highest sort order among on or off budget accounts, null if there are none
  suspend fun maxSortOrder(offBudget: Boolean): Double? = queries.withResult {
    getMaxSortOrder(offBudget).awaitAsOneOrNull()?.sort_order
  }

  // All non-tombstoned accounts (including closed) keyed by ID - schedules may reference closed
  // accounts
  suspend fun nameMap(): Map<AccountId, String?> = queries.withResult {
    getAllNames().awaitAsList().associate { it.id to it.name }
  }
}

value class AccountProperties(val balance: Amount, val transactionCount: Long)

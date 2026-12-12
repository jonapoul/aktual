package aktual.budget.navrail.vm

import aktual.budget.banksync.domain.NewTransactions
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.AccountGroupDao
import aktual.log
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine

@Inject
internal class DrawerAccountsLoader(
  private val accountDao: AccountDao,
  private val groupDao: AccountGroupDao,
  private val newTransactions: NewTransactions,
) {
  fun observe(): Flow<DrawerAccounts> =
    combine(
        accountDao.observeAllWithBalances(),
        groupDao.observeAllActive(),
        newTransactions.counts,
      ) { rows, groups, counts ->
        rows.toDrawerAccounts(groups, counts)
      }
      .catch { e -> log.e(TAG, e) { "Failed loading accounts" } }

  private companion object {
    const val TAG = "DrawerAccountsLoader"
  }
}

package aktual.budget.db.dao

import aktual.budget.db.BudgetDatabase
import app.cash.sqldelight.async.coroutines.awaitAsOne
import dev.zacsweers.metro.Inject

@Inject
class SyncHistoryDao(database: BudgetDatabase) {
  private val queries = database.messagesCrdtQueries

  // Ref packages/loot-core/src/server/sync/app.ts => getMessageCount()
  suspend fun messageCount(): Long = queries.countMessages().awaitAsOne()
}

package aktual.budget.sync.domain

import aktual.budget.db.buildDatabase
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.BudgetId
import aktual.test.inMemoryDriverFactory
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.use
import kotlin.time.Clock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal fun runSyncDaoTest(action: suspend TestScope.(SyncDao, SqlDriver) -> Unit) = runTest {
  inMemoryDriverFactory().create(BudgetId("abc-123"), server = null).use { driver ->
    action(SyncDao(buildDatabase(driver), driver, Clock.System), driver)
  }
}

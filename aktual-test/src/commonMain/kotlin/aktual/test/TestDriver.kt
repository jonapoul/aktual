package aktual.test

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.SqlDriverFactory
import aktual.budget.db.buildDatabase
import aktual.budget.model.BudgetId
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.use
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.Path

fun inMemoryDriverFactory(): SqlDriverFactory = SqlDriverFactory { _, _ -> testDriver(file = null) }

fun fileDriverFactory(file: Path): SqlDriverFactory = SqlDriverFactory { _, _ -> testDriver(file) }

// In memory if the file is null
internal expect fun testDriver(file: Path?): SqlDriver

fun runDatabaseTest(
  id: BudgetId = BudgetId("abc-123"),
  driverFactory: SqlDriverFactory = inMemoryDriverFactory(),
  action: suspend BudgetDatabase.(TestScope) -> Unit,
) = runTest {
  val driver = driverFactory.create(id, server = null)
  val database = buildDatabase(driver)
  driver.use { action(database, this) }
}

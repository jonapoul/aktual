package aktual.test

import aktual.budget.db.BudgetDatabase
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import okio.Path

internal actual fun testDriver(file: Path?): SqlDriver =
  SynchronousSqliteDriver(
    path = file?.toString() ?: ":memory:",
    schema = BudgetDatabase.Schema.synchronous(),
  )

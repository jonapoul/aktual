package aktual.test

import aktual.budget.db.BudgetDatabase
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.util.Properties
import okio.Path

internal actual fun testDriver(file: Path?): SqlDriver {
  // A Robolectric test registers the driver from its sandbox classloader, which DriverManager
  // then hides from plain JVM tests in the same process. Loading it here registers it for ours
  Class.forName("org.sqlite.JDBC")
  return JdbcSqliteDriver(
    url = if (file == null) JdbcSqliteDriver.IN_MEMORY else "jdbc:sqlite:$file",
    schema = BudgetDatabase.Schema.synchronous(),
    properties = Properties().apply { put("foreign_keys", "true") },
  )
}

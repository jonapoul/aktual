package aktual.test

import aktual.budget.db.BudgetDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.db.SqlDriver
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteConfiguration
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDriver
import okio.Path

internal actual fun testDriver(file: Path?): SqlDriver =
  AndroidxSqliteDriver(
    driver = BundledSQLiteDriver(),
    databaseType =
      if (file == null) Memory else AndroidxSqliteDatabaseType.File(file.toString()),
    schema = BudgetDatabase.Schema,
    configuration = AndroidxSqliteConfiguration(isForeignKeyConstraintsEnabled = true),
  )

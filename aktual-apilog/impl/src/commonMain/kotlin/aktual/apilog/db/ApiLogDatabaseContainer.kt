package aktual.apilog.db

import aktual.core.utils.AppDirectory
import aktual.di.AppScope
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteConfiguration
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDriver
import com.eygraber.sqldelight.androidx.driver.File
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
@ContributesTo(AppScope::class)
object ApiLogDatabaseContainer {
  const val FILE_NAME = "api-log.db"

  // The driver opens the file on first use, so this is safe to build on the main thread
  @Provides
  @SingleIn(AppScope::class)
  fun database(directory: AppDirectory): ApiLogDatabase {
    val file = (directory / FILE_NAME).toFile()
    val driver =
      AndroidxSqliteDriver(
        driver = BundledSQLiteDriver(),
        databaseType = AndroidxSqliteDatabaseType.File(file),
        schema = ApiLogDatabase.Schema,
        configuration = AndroidxSqliteConfiguration(journalMode = WAL),
      )
    return buildApiLogDatabase(driver)
  }
}

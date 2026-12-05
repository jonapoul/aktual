package aktual.budget.db

import aktual.budget.model.AccountGroupId
import aktual.budget.model.AccountId
import aktual.budget.model.BudgetId
import aktual.budget.model.CleanupGroupId
import aktual.budget.model.CustomReportId
import aktual.budget.model.SORT_INCREMENT
import aktual.budget.model.ScheduleId
import aktual.budget.model.TagId
import aktual.budget.utils.BudgetFiles
import aktual.test.CoTemporaryFolder
import aktual.test.contains
import aktual.test.testBudgetFiles
import alakazam.test.getResourceAsStream
import app.cash.burst.InterceptTest
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import assertk.assertThat
import assertk.assertions.exists
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class DatabaseMigrationTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  private lateinit var budgetFiles: BudgetFiles
  private lateinit var driver: SqlDriver

  @BeforeTest
  fun before() {
    budgetFiles = testBudgetFiles(temporaryFolder)
  }

  @AfterTest
  fun after() {
    driver.close()
  }

  @Test
  fun `Fresh database has all migrations seeded by onCreate`() = runTest {
    driver = AndroidxSqlDriverFactory(budgetFiles).create(BUDGET_ID, server = null)
    val db = buildDatabase(driver)
    migrateDatabase(driver, db)

    val recorded = db.migrationsQueries.getAll().awaitAsList()
    assertThat(recorded).isEqualTo(PreAktualMigrations + DatabaseMigrations.map { it.first })
  }

  @Test
  fun `Pre-Aktual migrations all come before Aktual's`() = runTest {
    driver = AndroidxSqlDriverFactory(budgetFiles).create(BUDGET_ID, server = null)
    assertThat(PreAktualMigrations).isEqualTo(PreAktualMigrations.sorted())
    assertThat(PreAktualMigrations.last() < DatabaseMigrations.first().first).isTrue()
  }

  @Test
  fun `Opening existing file and validate migrations`() = runTest {
    val file = loadDatabaseIntoFile()
    driver = AndroidxSqlDriverFactory(budgetFiles).create(BUDGET_ID, server = null)

    // DB starts at migration number 1738491452000
    val db = buildDatabase(driver)
    migrateDatabase(driver, db)

    assertThat(file).exists()

    assertViewHash(db)
    checkMigration1769000000000(db)
    checkMigration1778510362740(db)
    checkMigration1780099200000(db)
    checkMigration1780327681000(db)
    checkMigration1780606215000(db)
    checkMigration1780606215001()
    checkMigration1783004650757(db)
    checkMigration1787013118115(db)
    checkMigration1788468782000(db)
    checkAktualMigration1791936000000()
    checkMigration1792441821604(db)
  }

  // Verify that the file was opened at all
  private suspend fun assertViewHash(db: BudgetDatabase) {
    val viewHash = db.metaQueries.getValue(key = "view-hash").awaitAsOneOrNull()?.value_
    assertThat(viewHash).isEqualTo("c379fa428efd55a684aba4947ad054e0")
  }

  // Adds custom_upcoming_length column. migration sets to null by default
  private suspend fun checkMigration1769000000000(db: BudgetDatabase) {
    val customUpcomingLength =
      db.schedulesQueries.getCustomUpcomingLength(id = ScheduleId("schedule-id")).awaitAsOneOrNull()
    assertNull(customUpcomingLength)
  }

  // Adds cleanup_def column and cleanup_group table. migration sets to null by default
  private suspend fun checkMigration1778510362740(db: BudgetDatabase) {
    val cleanupGroup =
      db.cleanupGroupsQueries.getById(CleanupGroupId("cleanup-group")).awaitAsOneOrNull()
    assertNull(cleanupGroup)
  }

  // Adds show_trend_lines column to custom_reports. migration sets to 0 (false) by default
  private suspend fun checkMigration1780099200000(db: BudgetDatabase) {
    val showTrendLines =
      db.customReportsQueries
        .getShowTrendLines(id = CustomReportId("custom-report"))
        .awaitAsOneOrNull()
    assertNull(showTrendLines)
  }

  // Adds hidden column to tags. migration sets to 0 (false) by default
  private suspend fun checkMigration1780327681000(db: BudgetDatabase) {
    val hidden = db.tagsQueries.getHidden(id = TagId("tag-id")).awaitAsOneOrNull()
    assertNull(hidden)
  }

  // Adds bank_sync_status column to accounts. migration sets to null by default
  private suspend fun checkMigration1780606215000(db: BudgetDatabase) {
    val bankSyncStatus =
      db.accountsQueries.getBankSyncStatus(id = AccountId("account-id")).awaitAsOneOrNull()
    assertNull(bankSyncStatus)
  }

  // Adds idx_transactions_acct_tombstone and idx_transactions_schedule indexes to transactions.
  // These aren't visible in the typed schema, so query the indexes via PRAGMA against the driver.
  private suspend fun checkMigration1780606215001() {
    assertThat(driver.transactionIndexNames())
      .contains("idx_transactions_acct_tombstone")
      .contains("idx_transactions_schedule")
  }

  // Adds sort_order column to schedules. migration sets to 0 by default
  private suspend fun checkMigration1783004650757(db: BudgetDatabase) {
    val sortOrder =
      db.schedulesQueries.getSortOrder(id = ScheduleId("schedule-id")).awaitAsOneOrNull()
    assertNull(sortOrder)
  }

  // Adds account_groups table and account_group_id column to accounts. migration sets to null by
  // default
  private suspend fun checkMigration1787013118115(db: BudgetDatabase) {
    val accountGroup =
      db.accountGroupsQueries.getById(AccountGroupId("account-group")).awaitAsOneOrNull()
    assertNull(accountGroup)

    val accountGroupId =
      db.accountsQueries.getAccountGroupId(id = AccountId("account-id")).awaitAsOneOrNull()
    assertNull(accountGroupId)
  }

  // Adds messages_pending table
  private suspend fun checkMigration1788468782000(db: BudgetDatabase) {
    val pending =
      db.messagesPendingQueries
        .get(dataset = "dataset", row = "row", column = "column")
        .awaitAsOneOrNull()
    assertNull(pending)
  }

  // Adds sort_order column to dashboard_pages, backfilled in insertion order
  private suspend fun checkMigration1792441821604(db: BudgetDatabase) {
    val sortOrders = db.dashboardPagesQueries.getAll().awaitAsList().map { it.sort_order }
    assertThat(sortOrders).isEqualTo(sortOrders.sortedBy { it })
    assertThat(sortOrders.all { it != null && it % SORT_INCREMENT == 0.0 }).isTrue()
  }

  // Not upstream: creates the v_schedule_recurring view, which throws if it doesn't exist
  private suspend fun checkAktualMigration1791936000000() {
    driver
      .executeQuery(
        identifier = null,
        sql = "SELECT COUNT(*) FROM v_schedule_recurring",
        mapper = { cursor -> QueryResult.AsyncValue { cursor.next().await() } },
        parameters = 0,
      )
      .await()
  }

  private fun loadDatabaseIntoFile(): File {
    val databaseFile = budgetFiles.database(BUDGET_ID, server = null, mkdirs = true).toFile()
    getResourceAsStream("test-db.sqlite").use { input ->
      databaseFile.outputStream().use { output -> input.copyTo(output) }
    }
    return databaseFile
  }

  private companion object {
    val BUDGET_ID = BudgetId("abc-123")
  }
}

// PRAGMA index_list returns one row per index. Column 1 is the index name. SQLDelight can't
// generate a query for sqlite_master/PRAGMA, so we read it directly off the driver.
private suspend fun SqlDriver.transactionIndexNames(): List<String> =
  executeQuery(
      identifier = null,
      sql = "PRAGMA index_list(transactions)",
      parameters = 0,
      mapper = { cursor ->
        QueryResult.AsyncValue {
          buildList {
            while (cursor.next().await()) {
              cursor.getString(1)?.let { add(it) }
            }
          }
        }
      },
    )
    .await()

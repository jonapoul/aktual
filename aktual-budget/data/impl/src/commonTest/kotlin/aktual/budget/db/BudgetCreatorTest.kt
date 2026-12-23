package aktual.budget.db

import aktual.budget.db.dao.PreferencesDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.IsLocalOnly
import aktual.budget.model.SyncedPrefKey
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetSetup
import aktual.core.utils.UuidGenerator
import aktual.test.CoTemporaryFolder
import aktual.test.TestCoroutineContexts
import aktual.test.doesNotExistOn
import aktual.test.testBudgetFiles
import app.cash.burst.InterceptTest
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.use
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

class BudgetCreatorTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  private lateinit var files: BudgetFiles
  private var nextId = 0

  @BeforeTest
  fun before() {
    files = testBudgetFiles(temporaryFolder)
  }

  @Test
  fun `Write metadata without a cloud file ID`() = runTest {
    val metadata = creator()(BUDGET_ID, BudgetSetup("My Finances"))

    val expected = DbMetadata(id = BUDGET_ID.value, budgetName = "My Finances")
    assertThat(metadata).isEqualTo(expected)
    assertThat(files.readMetadata(BUDGET_ID, server = null)).isEqualTo(expected)
  }

  @Test
  fun `Seed the database like upstream's new budgets`() = runTest {
    creator()(BUDGET_ID, BudgetSetup("My Finances"))

    openDatabase { driver, db ->
      val groups = db.categoryGroupsQueries.getAllNames().awaitAsList().map { it.name }
      assertThat(groups).containsExactly("Usual Expenses", "Income", "Investments and Savings")
      assertThat(driver.count("categories")).isEqualTo(7L)
      assertThat(driver.count("category_mapping")).isEqualTo(7L)

      val pages = db.dashboardPagesQueries.getAll().awaitAsList()
      assertThat(pages).extracting(Dashboard_pages::name).containsExactly("Main")
      assertThat(db.dashboardQueries.getByPage(pages.single().id).awaitAsList()).hasSize(12)

      val migrations = db.migrationsQueries.getAll().awaitAsList()
      assertThat(migrations).isEqualTo(PreAktualMigrations + DatabaseMigrations.map { it.first })
    }
  }

  // Ported from upstream's packages/loot-core/src/server/main.test.ts (actualbudget/actual#9976)
  @Test
  fun `Start with the given preferences with nothing queued to sync`() = runTest {
    val setup =
      BudgetSetup(
        name = "Household",
        budgetType = Tracking,
        numberFormat = DotComma,
        hideFraction = true,
        dateFormat = DdMmYyyy,
        firstDayOfWeek = Monday,
      )
    creator()(BUDGET_ID, setup)

    openDatabase { driver, db ->
      val expected =
        mapOf(
          SyncedPrefKey.Global.BudgetType to "tracking",
          SyncedPrefKey.Global.NumberFormat to "dot-comma",
          SyncedPrefKey.Global.HideFraction to "true",
          SyncedPrefKey.Global.DateFormat to "dd/MM/yyyy",
          SyncedPrefKey.Global.FirstDayOfWeekIdx to "1",
        )
      val dao = PreferencesDao(db, TestCoroutineContexts(EmptyCoroutineContext))
      assertThat(expected.mapValues { [key] -> dao[key] }).isEqualTo(expected)
      assertThat(driver.count("messages_crdt")).isEqualTo(0L)
    }
  }

  // Ported from upstream's packages/loot-core/src/server/main.test.ts (actualbudget/actual#9976)
  @Test
  fun `Remember when a budget should stay on this device`() = runTest {
    val metadata = creator()(BUDGET_ID, BudgetSetup("Household", isLocalOnly = true))

    assertThat(metadata?.get(IsLocalOnly)).isEqualTo(true)
    assertThat(files.readMetadata(BUDGET_ID, server = null)).isEqualTo(metadata)
  }

  @Test
  fun `Give the clock a random node`() = runTest {
    // The clock takes the first UUID
    val uuids = UuidGenerator {
      if (nextId++ == 0) "01234567-89ab-cdef-0123-456789abcdef" else "id-$nextId"
    }
    creator(uuids)(BUDGET_ID, BudgetSetup("My Finances"))

    openDatabase { _, db ->
      val clock = db.messagesClockQueries.getFirst().awaitAsOneOrNull()?.clock
      val timestamp = clock?.get("timestamp")?.jsonPrimitive?.content
      assertThat(timestamp).isEqualTo("1970-01-01T00:00:00.000Z-0000-0123456789abcdef")
    }
  }

  @Test
  fun `Delete the directory on failure`() = runTest {
    val failing = SqlDriverFactory { _, _ -> error("Broken") }
    val creator =
      BudgetCreatorImpl(
        driverFactory = failing,
        files = files,
        uuids = UuidGenerator { "id-${nextId++}" },
        contexts = TestCoroutineContexts(EmptyCoroutineContext),
      )
    files.directory(BUDGET_ID, server = null, mkdirs = true)

    val metadata = creator(BUDGET_ID, BudgetSetup("My Finances"))

    assertThat(metadata).isNull()
    assertThat(files.directory(BUDGET_ID, server = null)).doesNotExistOn(files.fileSystem)
  }

  private fun creator(uuids: UuidGenerator = UuidGenerator { "id-${nextId++}" }) =
    BudgetCreatorImpl(
      driverFactory = AndroidxSqlDriverFactory(files),
      files = files,
      uuids = uuids,
      contexts = TestCoroutineContexts(EmptyCoroutineContext),
    )

  private suspend fun openDatabase(block: suspend (SqlDriver, BudgetDatabase) -> Unit) =
    AndroidxSqlDriverFactory(files).create(BUDGET_ID, server = null).use { driver ->
      block(driver, buildDatabase(driver))
    }

  private suspend fun SqlDriver.count(table: String): Long =
    executeQuery(
        identifier = null,
        sql = "SELECT COUNT(*) FROM $table",
        mapper = { cursor ->
          cursor.next()
          QueryResult.Value(cursor.getLong(0)!!)
        },
        parameters = 0,
      )
      .await()

  private companion object {
    val BUDGET_ID = BudgetId("new-budget")
  }
}

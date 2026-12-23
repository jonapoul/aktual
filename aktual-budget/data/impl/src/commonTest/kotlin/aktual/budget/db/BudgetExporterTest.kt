package aktual.budget.db

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.IsLocalOnly
import aktual.budget.utils.BudgetFiles
import aktual.test.CoTemporaryFolder
import aktual.test.TestBudgetLocalPreferences
import aktual.test.TestCalendar
import aktual.test.TestCoroutineContexts
import aktual.test.fileDriverFactory
import aktual.test.inMemoryDriverFactory
import aktual.test.testBudgetFiles
import app.cash.burst.InterceptTest
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import java.util.zip.ZipInputStream
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import okio.Path
import okio.buffer

class BudgetExporterTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  private lateinit var files: BudgetFiles

  @BeforeTest
  fun before() {
    files = testBudgetFiles(temporaryFolder)
  }

  // Ported from upstream's packages/loot-core/src/server/main.test.ts (actualbudget/actual#9976)
  @Test
  fun `Staying on this device isn't copied`() = runTest {
    inMemoryDriverFactory().create(ID, server = null).use { driver ->
      val metadata = DbMetadata(budgetName = "Household").set(IsLocalOnly, true)

      val export = exporter(driver, metadata).export()

      val json = unzip(export.path).getValue(METADATA_ENTRY).decodeToString()
      assertThat(Json.decodeFromString(DbMetadata.serializer(), json))
        .isEqualTo(DbMetadata(budgetName = "Household", resetClock = true))
    }
  }

  @Test
  fun `Zip holds the database and metadata asking for a new clock`() = runTest {
    inMemoryDriverFactory().create(ID, server = null).use { driver ->
      driver.execute(null, "INSERT INTO tags(id, tag) VALUES ('t1', 'food')", 0)
      val metadata = DbMetadata(budgetName = "My: Budget", groupId = "group")

      val export = exporter(driver, metadata).export()

      assertThat(export.fileName).isEqualTo("2026-11-22-My- Budget.zip")
      val entries = unzip(export.path)
      assertThat(entries.keys.toList()).containsExactly(DB_ENTRY, METADATA_ENTRY)

      val exportedMetadata =
        Json.decodeFromString(
          DbMetadata.serializer(),
          entries.getValue(METADATA_ENTRY).decodeToString(),
        )
      assertThat(exportedMetadata)
        .isEqualTo(DbMetadata(budgetName = "My: Budget", groupId = "group", resetClock = true))

      val dbFile = temporaryFolder.root / "exported.sqlite"
      files.fileSystem.write(dbFile) { write(entries.getValue(DB_ENTRY)) }
      fileDriverFactory(dbFile.toFile()).create(ID, server = null).use { exported ->
        assertThat(exported.count("tags")).isEqualTo(1L)
      }
    }
  }

  private fun exporter(driver: SqlDriver, metadata: DbMetadata) =
    BudgetExporterImpl(
      id = ID,
      driver = driver,
      files = files,
      preferences = TestBudgetLocalPreferences(metadata),
      calendar = TestCalendar(LocalDate(2026, 11, 22)),
      contexts = TestCoroutineContexts(EmptyCoroutineContext),
    )

  private fun unzip(path: Path): Map<String, ByteArray> = buildMap {
    files.fileSystem.source(path).buffer().inputStream().use { input ->
      ZipInputStream(input).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          put(entry.name, zis.readBytes())
          entry = zis.nextEntry
        }
      }
    }
  }

  private fun SqlDriver.count(table: String): Long =
    executeQuery(
        identifier = null,
        sql = "SELECT COUNT(*) FROM $table",
        mapper = { cursor ->
          cursor.next()
          QueryResult.Value(cursor.getLong(0)!!)
        },
        parameters = 0,
      )
      .value

  private companion object {
    val ID = BudgetId("abc-123")
  }
}

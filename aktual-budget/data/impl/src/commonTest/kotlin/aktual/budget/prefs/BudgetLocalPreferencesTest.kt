package aktual.budget.prefs

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.UserId
import aktual.budget.model.Timestamp
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.utils.CoroutineContexts
import aktual.di.AppCoroutineScope
import aktual.test.CoTemporaryFolder
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.testBudgetFiles
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink

class BudgetLocalPreferencesTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  private lateinit var files: BudgetFiles
  private lateinit var contexts: CoroutineContexts
  private lateinit var preferences: BudgetLocalPreferences

  @BeforeTest
  fun before() {
    files = testBudgetFiles(temporaryFolder)
    contexts = TestCoroutineContexts(EmptyCoroutineContext)
  }

  private fun TestScope.buildPreferences(metadata: DbMetadata) {
    preferences =
      BudgetLocalPreferencesImpl(
        id = BUDGET_ID,
        initial = metadata,
        server = None,
        files = files,
        coroutineScope = AppCoroutineScope(this),
        contexts = contexts,
      )
  }

  @Test
  fun `Not modifying metadata does nothing`() = runTest {
    // given
    val metadata = TEST_METADATA
    files.writeMetadata(BUDGET_ID, server = null, metadata)
    val previousWriteTime = fileModificationTime()

    // when
    buildPreferences(metadata)
    preferences.update {
      // no change
      metadata
    }

    // then
    advanceUntilIdle()
    val newWriteTime = fileModificationTime()
    assertThat(newWriteTime).isEqualTo(previousWriteTime)
  }

  @Test
  fun `Modifying metadata writes to file`() = runTest {
    // given
    val metadata = TEST_METADATA
    files.writeMetadata(BUDGET_ID, server = null, metadata)
    val previousWriteTime = fileModificationTime()

    // when
    buildPreferences(metadata)
    preferences.update { existing ->
      existing +
        mapOf(
          DbMetadataKey.intKey("some-new-key") to 123,
          BudgetName to "Hello World",
        )
    }

    // then
    advanceUntilIdle()
    val newWriteTime = fileModificationTime()
    assertThat(newWriteTime).isGreaterThan(previousWriteTime)
  }

  @Test
  fun `Observe key`() = runTest {
    // given
    val userId = "abc-123"
    val metadata = TEST_METADATA + (UserId to userId)
    files.writeMetadata(BUDGET_ID, server = null, metadata)

    // when
    buildPreferences(metadata)
    advanceUntilIdle()

    // then
    preferences.observe(UserId).test {
      assertThatNextEmissionIsEqualTo(userId)

      preferences.update { metadata -> metadata - UserId }
      assertThatNextEmissionIsEqualTo(null)

      preferences.update { metadata -> metadata + (UserId to "def-456") }
      assertThatNextEmissionIsEqualTo("def-456")

      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Modifying local-only metadata writes to file`() = runTest {
    // given
    val metadata = TEST_METADATA - CloudFileId
    files.writeMetadata(BUDGET_ID, server = null, metadata)

    // when
    buildPreferences(metadata)
    preferences.update { existing -> existing + (BudgetName to "Hello World") }

    // then
    advanceUntilIdle()
    assertThat(files.readMetadata(BUDGET_ID, server = null)?.get(BudgetName))
      .isEqualTo("Hello World")
  }

  @Test
  fun `Failing to write metadata keeps the update`() = runTest {
    // given
    files = BudgetFiles(FailingSinkFileSystem(files.fileSystem), files.directoryPath)
    buildPreferences(TEST_METADATA)

    // when
    preferences.update { existing -> existing + (BudgetName to "Hello World") }

    // then
    advanceUntilIdle()
    assertThat(preferences.value[BudgetName]).isEqualTo("Hello World")
  }

  private class FailingSinkFileSystem(delegate: FileSystem) : ForwardingFileSystem(delegate) {
    override fun sink(file: Path, mustCreate: Boolean): Sink = throw IOException("No such file")
  }

  private fun fileModificationTime(): Long =
    files.fileSystem.metadata(files.metadata(BUDGET_ID, server = null)).lastModifiedAtMillis!!

  private companion object {
    val BUDGET_ID = BudgetId("cf2b43ee-8067-48ed-ab5b-4e4e5531056e")

    val TEST_METADATA =
      DbMetadata(
        id = "My-Finances-e742ff8",
        budgetName = "Test Budget",
        cloudFileId = BUDGET_ID,
        groupId = "ee90358a-f73e-4aa5-a922-653190fd31b7",
        encryptKeyId = null,
        resetClock = true,
        userId = "583b50fe-3c55-42ca-9f09-a14ecd38677f",
        lastUploaded = LocalDate.parse("2025-02-27"),
        lastScheduleRun = LocalDate.parse("2025-03-03"),
        lastSyncedTimestamp =
          Timestamp(
            instant = Instant.parse("2025-02-27T19:18:25.454Z"),
            counter = 0L,
            node = "93836f5283a57c87",
          ),
      )
  }
}

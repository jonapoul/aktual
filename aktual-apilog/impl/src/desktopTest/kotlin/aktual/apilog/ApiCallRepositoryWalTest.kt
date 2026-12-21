package aktual.apilog

import aktual.apilog.db.ApiLogDatabaseContainer.FILE_NAME
import aktual.apilog.db.apiLogDriver
import aktual.apilog.db.buildApiLogDatabase
import aktual.core.utils.AppDirectory
import aktual.di.AppCoroutineScope
import aktual.prefs.AppPreferencesImpl
import aktual.test.CoTemporaryFolder
import aktual.test.TestClock
import aktual.test.TestCoroutineContexts
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isLessThan
import assertk.assertions.isTrue
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import okio.FileSystem.Companion.SYSTEM

// Uses the app's own driver, since in WAL mode VACUUM writes into the -wal file
class ApiCallRepositoryWalTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  @Test
  fun `Clear shrinks the database and its WAL file`() = runTest {
    val driver = apiLogDriver(temporaryFolder.root / FILE_NAME)
    try {
      val repository =
        ApiCallRepositoryImpl(
          database = buildApiLogDatabase(driver),
          scope = AppCoroutineScope(backgroundScope),
          contexts = TestCoroutineContexts(EmptyCoroutineContext),
          clock = TestClock { NOW },
          preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher)),
          directory = AppDirectory { temporaryFolder.root },
          fileSystem = SYSTEM,
        )
      repeat(CALLS) { repository.record(bigCall()) }
      // The driver writes on its own threads
      repository.observeCalls().first { it.size == CALLS }
      assertThat(SYSTEM.exists(temporaryFolder.root / "$FILE_NAME-wal")).isTrue()
      val before = repository.storageSize()

      repository.clear()
      assertThat(repository.storageSize()).isLessThan(before / 2)
    } finally {
      driver.close()
    }
  }

  private fun bigCall(): ApiCall {
    val body = ApiBody(ByteArray(BODY_SIZE).toByteString(), BODY_SIZE.toLong(), truncated = false)
    return ApiCall(
      client = Actual,
      method = "POST",
      url = "https://example.com/sync/sync",
      endpoint = "/sync/sync",
      startedAt = NOW,
      duration = 100.milliseconds,
      outcome = Success,
      statusCode = 200,
      error = null,
      request = ApiMessage(emptyList(), "application/actual-sync", body),
      response = null,
    )
  }

  private companion object {
    val NOW: Instant = Instant.parse("2026-12-20T12:00:00Z")
    const val BODY_SIZE = 64 * 1024
    const val CALLS = 30
  }
}

package aktual.budget.sync.domain

import aktual.api.client.ResetRejectedException
import aktual.api.model.account.FailureReason
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.model.Timestamp
import aktual.budget.utils.ResetSyncResult
import aktual.budget.utils.UploadResult
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.core.model.Token
import aktual.test.TestBudgetLocalPreferences
import aktual.test.TestBudgetSync
import app.cash.sqldelight.async.coroutines.await
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8
import okio.IOException

class BudgetSyncResetterTest {
  private val api = TestBudgetSyncApi()
  private val sync = TestBudgetSync()
  private val uploads = mutableListOf<DbMetadata>()

  @Test
  fun `Resets the server and local sync data then uploads`() = runSyncDaoTest { dao, _ ->
    val prefs = TestBudgetLocalPreferences(SYNCED)

    val result = resetter(dao, prefs).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Success(droppedMessages = false))
    assertThat(api.resets).containsExactly(CLOUD_ID)
    assertThat(sync.cancelled).isEqualTo(1)
    assertThat(dao.getClockTimestamp().node).isEqualTo(NODE)
    assertThat(uploads).containsExactly(DbMetadata(cloudFileId = CLOUD_ID))
  }

  @Test
  fun `Flags dropped messages`() = runSyncDaoTest { dao, driver ->
    driver.await(
      identifier = null,
      sql =
        "INSERT INTO messages_pending (dataset, row, column, timestamp, value) " +
          "VALUES ('notes', 'a', 'note', '$LAST_SYNCED', 'S:x')",
      parameters = 0,
    )

    val result = resetter(dao, TestBudgetLocalPreferences(SYNCED)).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Success(droppedMessages = true))
  }

  @Test
  fun `Encrypted budget with the server's key`() = runSyncDaoTest { dao, _ ->
    api.keyId = KEY_ID
    val prefs = TestBudgetLocalPreferences(ENCRYPTED)

    val result = resetter(dao, prefs, keys = mapOf(KEY_ID to KEY)).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Success(droppedMessages = false))
  }

  @Test
  fun `Key on the server differs`() = runSyncDaoTest { dao, _ ->
    api.keyId = KeyId("newer")
    val prefs = TestBudgetLocalPreferences(ENCRYPTED)

    val result = resetter(dao, prefs, keys = mapOf(KEY_ID to KEY)).reset()

    assertThat(result).isEqualTo(FileHasNewKey)
    assertThat(api.resets).isEmpty()
    assertThat(prefs.value).isEqualTo(ENCRYPTED)
    assertThat(uploads).isEmpty()
  }

  @Test
  fun `Server encrypts but this device has no key`() = runSyncDaoTest { dao, _ ->
    api.keyId = KEY_ID
    val prefs = TestBudgetLocalPreferences(ENCRYPTED)

    val result = resetter(dao, prefs, keys = emptyMap()).reset()

    assertThat(result).isEqualTo(FileHasNewKey)
    assertThat(api.resets).isEmpty()
  }

  @Test
  fun `Server encrypts but the budget doesn't`() = runSyncDaoTest { dao, _ ->
    api.keyId = KEY_ID

    val result = resetter(dao, TestBudgetLocalPreferences(SYNCED)).reset()

    assertThat(result).isEqualTo(FileHasNewKey)
  }

  @Test
  fun `Unreachable server while checking the key`() = runSyncDaoTest { dao, _ ->
    api.keyFailure = IOException("offline")

    val result = resetter(dao, TestBudgetLocalPreferences(SYNCED)).reset()

    assertThat(result).isEqualTo(Unreachable)
    assertThat(api.resets).isEmpty()
  }

  @Test
  fun `Server refuses the reset`() = runSyncDaoTest { dao, _ ->
    api.resetFailure = ResetRejectedException(FailureReason("file-access-not-allowed"))
    val prefs = TestBudgetLocalPreferences(SYNCED)

    val result = resetter(dao, prefs).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Rejected("file-access-not-allowed"))
    assertThat(sync.cancelled).isEqualTo(0)
    assertThat(prefs.value).isEqualTo(SYNCED)
    assertThat(uploads).isEmpty()
  }

  @Test
  fun `Upload failure`() = runSyncDaoTest { dao, _ ->
    val result = resetter(dao, TestBudgetLocalPreferences(SYNCED), upload = Unreachable).reset()

    assertThat(result).isEqualTo(ResetSyncResult.UploadFailed(UploadResult.Unreachable))
  }

  @Test
  fun `No server`() = runSyncDaoTest { dao, _ ->
    val result = resetter(dao, TestBudgetLocalPreferences(SYNCED), server = None).reset()

    assertThat(result).isEqualTo(NoServer)
    assertThat(api.resets).isEmpty()
  }

  @Test
  fun `Budget not on the server`() = runSyncDaoTest { dao, _ ->
    val result = resetter(dao, TestBudgetLocalPreferences(DbMetadata())).reset()

    assertThat(result).isEqualTo(NoServer)
  }

  private fun resetter(
    syncDao: SyncDao,
    prefs: TestBudgetLocalPreferences,
    server: BudgetServer = BudgetServer.Remote(Demo, Token("token")),
    keys: Map<KeyId, ByteString> = emptyMap(),
    upload: UploadResult = Success,
  ) =
    BudgetSyncResetterImpl(
      server = server,
      api = api,
      preferences = prefs,
      syncDao = syncDao,
      keys = { keyId -> keys[keyId] },
      uploader = {
        uploads += prefs.value
        upload
      },
      sync = sync,
      uuids = { UUID },
    )

  private companion object {
    val CLOUD_ID = BudgetId("0f8b1c2e-3d4a-4b5c-9e6f-0a1b2c3d4e5f")
    val KEY_ID = KeyId("key")
    val KEY = "secret".encodeUtf8()
    const val UUID = "8d1f3a52-77c0-4e0b-9a3e-93836f5283a5"
    val NODE = Timestamp.clientId(UUID)
    val LAST_SYNCED = "2026-11-01T10:00:00.000Z-0000-$NODE"
    val SYNCED =
      DbMetadata(
        cloudFileId = CLOUD_ID,
        groupId = "group",
        lastSyncedTimestamp = Timestamp.parse(LAST_SYNCED),
        lastUploaded = LocalDate(2026, 11, 1),
      )
    val ENCRYPTED = SYNCED.set(EncryptKeyId, KEY_ID.value)
  }
}

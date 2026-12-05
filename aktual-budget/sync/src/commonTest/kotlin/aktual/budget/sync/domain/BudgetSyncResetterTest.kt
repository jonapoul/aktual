package aktual.budget.sync.domain

import aktual.api.client.BudgetSyncApi
import aktual.api.client.ResetRejectedException
import aktual.api.model.account.FailureReason
import aktual.api.model.sync.EncryptMeta
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.model.SyncResponse
import aktual.budget.model.Timestamp
import aktual.budget.utils.ResetSyncResult
import aktual.budget.utils.UploadResult
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.core.model.Token
import aktual.test.TestBudgetLocalPreferences
import aktual.test.TestBudgetSync
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8
import okio.IOException

class BudgetSyncResetterTest {
  private val api = TestBudgetSyncApi()
  private val sync = TestBudgetSync()
  private val syncDao = mockk<SyncDao> { coEvery { resetSync(any()) } returns 0 }
  private val uploads = mutableListOf<DbMetadata>()

  @Test
  fun `Resets the server and local sync data, then uploads`() = runTest {
    val prefs = TestBudgetLocalPreferences(SYNCED)

    val result = resetter(prefs).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Success(droppedMessages = false))
    assertThat(api.resets).containsExactly(CLOUD_ID)
    assertThat(sync.cancelled).isEqualTo(1)
    coVerify { syncDao.resetSync(NODE) }
    assertThat(uploads).containsExactly(DbMetadata(cloudFileId = CLOUD_ID))
  }

  @Test
  fun `Flags dropped messages`() = runTest {
    coEvery { syncDao.resetSync(any()) } returns 2

    val result = resetter(TestBudgetLocalPreferences(SYNCED)).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Success(droppedMessages = true))
  }

  @Test
  fun `Encrypted budget with the server's key`() = runTest {
    api.keyId = KEY_ID
    val prefs = TestBudgetLocalPreferences(ENCRYPTED)

    val result = resetter(prefs, keys = mapOf(KEY_ID to KEY)).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Success(droppedMessages = false))
  }

  @Test
  fun `Key on the server differs`() = runTest {
    api.keyId = KeyId("newer")
    val prefs = TestBudgetLocalPreferences(ENCRYPTED)

    val result = resetter(prefs, keys = mapOf(KEY_ID to KEY)).reset()

    assertThat(result).isEqualTo(FileHasNewKey)
    assertThat(api.resets).isEmpty()
    assertThat(prefs.value).isEqualTo(ENCRYPTED)
    assertThat(uploads).isEmpty()
  }

  @Test
  fun `Server encrypts but this device has no key`() = runTest {
    api.keyId = KEY_ID
    val prefs = TestBudgetLocalPreferences(ENCRYPTED)

    val result = resetter(prefs, keys = emptyMap()).reset()

    assertThat(result).isEqualTo(FileHasNewKey)
    assertThat(api.resets).isEmpty()
  }

  @Test
  fun `Server encrypts but the budget doesn't`() = runTest {
    api.keyId = KEY_ID

    val result = resetter(TestBudgetLocalPreferences(SYNCED)).reset()

    assertThat(result).isEqualTo(FileHasNewKey)
  }

  @Test
  fun `Unreachable server while checking the key`() = runTest {
    api.keyFailure = IOException("offline")

    val result = resetter(TestBudgetLocalPreferences(SYNCED)).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Unreachable)
    assertThat(api.resets).isEmpty()
  }

  @Test
  fun `Server refuses the reset`() = runTest {
    api.resetFailure = ResetRejectedException(FailureReason("file-access-not-allowed"))
    val prefs = TestBudgetLocalPreferences(SYNCED)

    val result = resetter(prefs).reset()

    assertThat(result).isEqualTo(ResetSyncResult.Rejected("file-access-not-allowed"))
    assertThat(sync.cancelled).isEqualTo(0)
    assertThat(prefs.value).isEqualTo(SYNCED)
    assertThat(uploads).isEmpty()
  }

  @Test
  fun `Upload failure`() = runTest {
    val result = resetter(TestBudgetLocalPreferences(SYNCED), upload = UploadResult.Unreachable)
      .reset()

    assertThat(result).isEqualTo(ResetSyncResult.UploadFailed(UploadResult.Unreachable))
  }

  @Test
  fun `No server`() = runTest {
    val result = resetter(TestBudgetLocalPreferences(SYNCED), server = None).reset()

    assertThat(result).isEqualTo(NoServer)
    assertThat(api.resets).isEmpty()
  }

  @Test
  fun `Budget not on the server`() = runTest {
    val result = resetter(TestBudgetLocalPreferences(DbMetadata())).reset()

    assertThat(result).isEqualTo(NoServer)
  }

  private fun resetter(
    prefs: TestBudgetLocalPreferences,
    server: BudgetServer = BudgetServer.Remote(Demo, Token("token")),
    keys: Map<KeyId, ByteString> = emptyMap(),
    upload: UploadResult = UploadResult.Success,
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

  private class TestBudgetSyncApi : BudgetSyncApi {
    var keyId: KeyId? = null
    var keyFailure: Exception? = null
    var resetFailure: Exception? = null
    val resets = mutableListOf<BudgetId>()

    override suspend fun syncBudget(requestBody: ByteString): SyncResponse = error("Unused")

    override suspend fun renameBudget(id: BudgetId, name: String) = error("Unused")

    override suspend fun uploadBudget(
      id: BudgetId,
      name: String,
      groupId: String?,
      zip: ByteArray,
      meta: EncryptMeta?,
    ): String = error("Unused")

    override suspend fun fetchKeyId(id: BudgetId): KeyId? {
      keyFailure?.let { throw it }
      return keyId
    }

    override suspend fun resetBudget(id: BudgetId) {
      resetFailure?.let { throw it }
      resets += id
    }
  }

  private companion object {
    val CLOUD_ID = BudgetId("0f8b1c2e-3d4a-4b5c-9e6f-0a1b2c3d4e5f")
    val KEY_ID = KeyId("key")
    val KEY = "secret".encodeUtf8()
    const val UUID = "8d1f3a52-77c0-4e0b-9a3e-93836f5283a5"
    val NODE = Timestamp.clientId(UUID)
    val SYNCED =
      DbMetadata(
        cloudFileId = CLOUD_ID,
        groupId = "group",
        lastSyncedTimestamp = Timestamp.parse("2026-11-01T10:00:00.000Z-0000-$NODE"),
        lastUploaded = LocalDate(2026, 11, 1),
      )
    val ENCRYPTED = SYNCED.set(EncryptKeyId, KEY_ID.value)
  }
}

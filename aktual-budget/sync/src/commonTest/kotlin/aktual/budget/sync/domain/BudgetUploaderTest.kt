package aktual.budget.sync.domain

import aktual.api.client.BudgetSyncApi
import aktual.api.client.UploadRejectedException
import aktual.api.model.sync.EncryptMeta
import aktual.budget.encryption.EncryptResult
import aktual.budget.encryption.FileEncrypter
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.IsLocalOnly
import aktual.budget.model.SyncResponse
import aktual.budget.utils.BudgetExport
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.UploadResult
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.core.model.Token
import aktual.test.CoTemporaryFolder
import aktual.test.TestBudgetLocalPreferences
import aktual.test.TestBudgetSync
import aktual.test.TestCoroutineContexts
import aktual.test.doesNotExistOn
import aktual.test.testBudgetFiles
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8

class BudgetUploaderTest {
  @InterceptTest val temporaryFolder = CoTemporaryFolder()

  private lateinit var files: BudgetFiles
  private val api = TestBudgetSyncApi()
  private val sync = TestBudgetSync()

  @BeforeTest
  fun before() {
    files = testBudgetFiles(temporaryFolder)
  }

  @Test
  fun `Upload a new budget and save its cloud IDs`() = runTest {
    val prefs = TestBudgetLocalPreferences(DbMetadata(budgetName = "Household"))

    val result = uploader(prefs).upload(isStartingToSync = false)

    assertThat(result).isEqualTo(Success)
    assertThat(api.uploads).containsExactly(Upload(CLOUD_ID, "Household", null, ZIP))
    assertThat(prefs.value)
      .isEqualTo(
        DbMetadata(
          budgetName = "Household",
          cloudFileId = CLOUD_ID,
          groupId = GROUP_ID,
          lastUploaded = TODAY,
        ),
      )
    assertThat(sync.scheduled).isEqualTo(1)
    assertThat(zipPath()).doesNotExistOn(files.fileSystem)
  }

  @Test
  fun `Reuse existing cloud IDs`() = runTest {
    val existing = BudgetId("existing")
    val prefs =
      TestBudgetLocalPreferences(
        DbMetadata(budgetName = "Household", cloudFileId = existing, groupId = "old-group"),
      )

    uploader(prefs).upload(isStartingToSync = false)

    assertThat(api.uploads).containsExactly(Upload(existing, "Household", "old-group", ZIP))
  }

  @Test
  fun `Keep the budget local when the server rejects it`() = runTest {
    val prefs = TestBudgetLocalPreferences(DbMetadata(budgetName = "Household"))
    api.failure = UploadRejectedException(Unauthorized)

    val result = uploader(prefs).upload(isStartingToSync = false)

    assertThat(result).isEqualTo(UploadResult.Rejected("unauthorized"))
    assertThat(prefs.value).isEqualTo(DbMetadata(budgetName = "Household"))
    assertThat(sync.scheduled).isEqualTo(0)
    assertThat(zipPath()).doesNotExistOn(files.fileSystem)
  }

  // Ported from upstream's packages/loot-core/src/server/main.test.ts (actualbudget/actual#9976)
  @Test
  fun `Only upload a budget kept on this device once asked to start syncing`() = runTest {
    val prefs =
      TestBudgetLocalPreferences(DbMetadata(budgetName = "Household").set(IsLocalOnly, true))

    assertThat(uploader(prefs).upload(isStartingToSync = false)).isEqualTo(LocalOnly)
    assertThat(api.uploads).isEmpty()
    assertThat(prefs[IsLocalOnly]).isEqualTo(true)

    assertThat(uploader(prefs).upload(isStartingToSync = true)).isEqualTo(Success)
    assertThat(api.uploads).containsExactly(Upload(CLOUD_ID, "Household", null, ZIP))
    assertThat(prefs[IsLocalOnly]).isEqualTo(false)
    assertThat(sync.scheduled).isEqualTo(1)
  }

  // Ported from upstream's packages/loot-core/src/server/main.test.ts (actualbudget/actual#9976)
  @Test
  fun `Budgets stay on this device when their first upload fails`() = runTest {
    val prefs = TestBudgetLocalPreferences(DbMetadata().set(IsLocalOnly, true))
    api.failure = UploadRejectedException(Unauthorized)

    val result = uploader(prefs).upload(isStartingToSync = true)

    assertThat(result).isEqualTo(UploadResult.Rejected("unauthorized"))
    assertThat(prefs[IsLocalOnly]).isEqualTo(true)
    assertThat(sync.scheduled).isEqualTo(0)
  }

  @Test
  fun `Budgets already on the server upload whatever was chosen before`() = runTest {
    val metadata = DbMetadata(cloudFileId = CLOUD_ID).set(IsLocalOnly, true)

    val result = uploader(TestBudgetLocalPreferences(metadata)).upload(isStartingToSync = false)

    assertThat(result).isEqualTo(Success)
  }

  @Test
  fun `No server`() = runTest {
    val result =
      uploader(TestBudgetLocalPreferences(), server = None).upload(isStartingToSync = false)

    assertThat(result).isEqualTo(NoServer)
    assertThat(api.uploads).isEmpty()
  }

  @Test
  fun `Encrypted budgets upload the encrypted zip with its meta`() = runTest {
    val prefs =
      TestBudgetLocalPreferences(DbMetadata(budgetName = "Household", encryptKeyId = "key"))

    val result = uploader(prefs).upload(isStartingToSync = false)

    assertThat(result).isEqualTo(Success)
    assertThat(api.uploads).containsExactly(Upload(CLOUD_ID, "Household", null, ENCRYPTED))
    assertThat(api.metas).containsExactly(META)
    assertThat(files.encryptedZip(CLOUD_ID)).doesNotExistOn(files.fileSystem)
    assertThat(zipPath()).doesNotExistOn(files.fileSystem)
  }

  @Test
  fun `Encrypted budgets need the key`() = runTest {
    val prefs = TestBudgetLocalPreferences(DbMetadata(encryptKeyId = "key"))

    val result =
      uploader(prefs, encrypter = { _, _, _ -> EncryptResult.MissingKey })
        .upload(isStartingToSync = false)

    assertThat(result).isEqualTo(MissingKey)
    assertThat(api.uploads).isEmpty()
    assertThat(zipPath()).doesNotExistOn(files.fileSystem)
  }

  @Test
  fun `Encryption failure`() = runTest {
    val prefs = TestBudgetLocalPreferences(DbMetadata(encryptKeyId = "key"))
    val encrypter = FileEncrypter { _, _, _ -> EncryptResult.OtherFailure("broken") }

    val result = uploader(prefs, encrypter = encrypter).upload(isStartingToSync = false)

    assertThat(result).isEqualTo(EncryptFailed)
    assertThat(api.uploads).isEmpty()
  }

  private fun zipPath() = temporaryFolder.root / "export.zip"

  private fun uploader(
    prefs: TestBudgetLocalPreferences,
    server: BudgetServer = BudgetServer.Remote(Demo, Token("token")),
    encrypter: FileEncrypter = FileEncrypter { id, keyId, _ ->
      val path = files.encryptedZip(id, mkdirs = true)
      files.fileSystem.write(path) { write(ENCRYPTED) }
      EncryptResult.EncryptedFile(path, META.copy(keyId = keyId))
    },
  ) =
    BudgetUploaderImpl(
      server = server,
      exporter = {
        files.fileSystem.write(zipPath()) { write(ZIP) }
        BudgetExport(zipPath(), "export.zip")
      },
      encrypter = encrypter,
      api = api,
      preferences = prefs,
      files = files,
      sync = sync,
      uuids = { CLOUD_ID.value },
      calendar = { TODAY },
      contexts = TestCoroutineContexts(EmptyCoroutineContext),
    )

  private data class Upload(
    val id: BudgetId,
    val name: String,
    val groupId: String?,
    val zip: List<Byte>,
  ) {
    constructor(
      id: BudgetId,
      name: String,
      groupId: String?,
      zip: ByteArray,
    ) : this(id, name, groupId, zip.toList())
  }

  private class TestBudgetSyncApi : BudgetSyncApi {
    val uploads = mutableListOf<Upload>()
    val metas = mutableListOf<EncryptMeta>()
    var failure: Exception? = null

    override suspend fun syncBudget(requestBody: ByteString): SyncResponse = error("Unused")

    override suspend fun renameBudget(id: BudgetId, name: String) = error("Unused")

    override suspend fun uploadBudget(
      id: BudgetId,
      name: String,
      groupId: String?,
      zip: ByteArray,
      meta: EncryptMeta?,
    ): String {
      failure?.let { throw it }
      uploads += Upload(id, name, groupId, zip)
      meta?.let(metas::add)
      return GROUP_ID
    }

    override suspend fun fetchKeyId(id: BudgetId): KeyId? = error("Unused")

    override suspend fun resetBudget(id: BudgetId) = error("Unused")
  }

  private companion object {
    val CLOUD_ID = BudgetId("0f8b1c2e-3d4a-4b5c-9e6f-0a1b2c3d4e5f")
    const val GROUP_ID = "group"
    val TODAY = LocalDate(2026, 11, 23)
    val ZIP = byteArrayOf(1, 2, 3)
    val ENCRYPTED = byteArrayOf(4, 5, 6)
    val META =
      EncryptMeta(
        keyId = KeyId("key"),
        algorithm = "aes-256-gcm",
        iv = "iv".encodeUtf8(),
        authTag = "tag".encodeUtf8(),
      )
  }
}

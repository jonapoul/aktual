package aktual.budget.sync.domain

import aktual.api.client.BudgetSyncApi
import aktual.api.client.UploadRejectedException
import aktual.api.model.sync.EncryptMeta
import aktual.budget.encryption.EncryptResult
import aktual.budget.encryption.FileEncrypter
import aktual.budget.encryption.Meta
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.utils.BudgetExporter
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.budget.utils.BudgetUploader
import aktual.budget.utils.UploadResult
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.core.utils.Calendar
import aktual.core.utils.UuidGenerator
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetScope
import aktual.log
import alakazam.kotlin.CoroutineContexts
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okio.Path

/** Adapted from upload() in packages/loot-core/src/server/cloud-storage.ts */
@Inject
@ContributesBinding(BudgetScope::class)
class BudgetUploaderImpl
internal constructor(
  private val server: BudgetServer,
  private val exporter: BudgetExporter,
  private val encrypter: FileEncrypter,
  private val api: BudgetSyncApi,
  private val preferences: BudgetLocalPreferences,
  private val files: BudgetFiles,
  private val sync: BudgetSync,
  private val uuids: UuidGenerator,
  private val calendar: Calendar,
  private val contexts: CoroutineContexts,
) : BudgetUploader {
  override suspend fun upload(): UploadResult {
    if (server !is Remote) return NoServer

    val metadata = preferences.value
    val keyId = metadata[EncryptKeyId]?.let(::KeyId)
    val cloudFileId = metadata[CloudFileId] ?: uuids(::BudgetId)
    val tempFiles = mutableListOf<Path>()
    return runCatchingCancellable<UploadResult>(
      attempt = {
        val zipPath = exporter.export().path.also(tempFiles::add)
        var uploadPath = zipPath
        var meta: EncryptMeta? = null
        if (keyId != null) {
          when (val result = encrypter(cloudFileId, keyId, zipPath)) {
            is EncryptResult.EncryptedFile -> {
              uploadPath = result.path.also(tempFiles::add)
              meta = result.meta.toApi()
            }
            is EncryptResult.EncryptedBuffer -> error("Expected a file, got $result")
            MissingKey -> return@runCatchingCancellable UploadResult.MissingKey
            is EncryptResult.Failure -> {
              log.w { "Failed encrypting $cloudFileId: $result" }
              return@runCatchingCancellable EncryptFailed
            }
          }
        }

        val zip = withContext(contexts.io) { files.fileSystem.read(uploadPath) { readByteArray() } }
        val groupId =
          api.uploadBudget(
            id = cloudFileId,
            name = metadata[BudgetName].orEmpty(),
            groupId = metadata[GroupId],
            zip = zip,
            meta = meta,
          )
        preferences.update { previous ->
          previous
            .set(CloudFileId, cloudFileId)
            .set(GroupId, groupId)
            .set(LastUploaded, calendar.today())
        }
        log.i { "Uploaded as $cloudFileId" }

        // Fills the server's empty message log
        sync.schedule()
        Success
      },
      onFailure = { e ->
        log.w(e) { "Failed uploading as $cloudFileId" }
        if (e is UploadRejectedException) {
          UploadResult.Rejected(e.reason.reason)
        } else {
          @Suppress("RedundantQualifier") UploadResult.Unreachable
        }
      },
      finally = {
        withContext(contexts.io) {
          tempFiles.forEach { path -> files.fileSystem.delete(path, mustExist = false) }
        }
      },
    )
  }

  private fun Meta.toApi() =
    EncryptMeta(keyId = keyId, algorithm = algorithm, iv = iv, authTag = authTag)
}

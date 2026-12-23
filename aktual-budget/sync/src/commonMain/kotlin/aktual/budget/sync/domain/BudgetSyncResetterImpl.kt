package aktual.budget.sync.domain

import aktual.api.client.BudgetSyncApi
import aktual.api.client.ResetRejectedException
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.DbMetadataKey.Companion.LastSyncedTimestamp
import aktual.budget.model.DbMetadataKey.Companion.LastUploaded
import aktual.budget.model.Timestamp
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.budget.utils.BudgetSyncResetter
import aktual.budget.utils.BudgetUploader
import aktual.budget.utils.ResetSyncResult
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.core.utils.EncryptionKeys
import aktual.core.utils.UuidGenerator
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.update

/** Adapted from resetSync() in packages/loot-core/src/server/sync/reset.ts */
@Inject
@ContributesBinding(BudgetScope::class)
class BudgetSyncResetterImpl
internal constructor(
  private val server: BudgetServer,
  private val api: BudgetSyncApi,
  private val preferences: BudgetLocalPreferences,
  private val syncDao: SyncDao,
  private val keys: EncryptionKeys,
  private val uploader: BudgetUploader,
  private val sync: BudgetSync,
  private val uuids: UuidGenerator,
) : BudgetSyncResetter {
  override suspend fun reset(): ResetSyncResult {
    val cloudFileId = preferences[CloudFileId]
    if (server !is Remote || cloudFileId == null) return NoServer

    // Never upload with an outdated key, or unencrypted when the server expects a key
    checkKey(cloudFileId)?.let {
      return it
    }
    resetOnServer(cloudFileId)?.let {
      return it
    }

    sync.cancel()
    val dropped = syncDao.resetSync(node = Timestamp.clientId(uuids()))
    if (dropped > 0) log.w { "Dropped $dropped pending messages" }

    preferences.update { previous -> previous - listOf(GroupId, LastSyncedTimestamp, LastUploaded) }

    return when (val result = uploader.upload(isStartingToSync = false)) {
      Success -> ResetSyncResult.Success(droppedMessages = dropped > 0)
      is Failure -> ResetSyncResult.UploadFailed(result)
    }
  }

  private suspend fun checkKey(cloudFileId: BudgetId): ResetSyncResult.Failure? =
    runSuspendCatching {
      isKeyValid(cloudFileId)
    }
    .onFailure { e -> log.w(e) { "Failed checking the key of $cloudFileId" } }
    .fold(
      onSuccess = { isValid -> if (isValid) null else FileHasNewKey },
      onFailure = { Unreachable },
    )

  private suspend fun isKeyValid(cloudFileId: BudgetId): Boolean {
    val serverKeyId = api.fetchKeyId(cloudFileId)
    val localKeyId = preferences[EncryptKeyId]?.let(::KeyId)
    return serverKeyId == localKeyId && (localKeyId == null || keys[localKeyId] != null)
  }

  private suspend fun resetOnServer(cloudFileId: BudgetId): ResetSyncResult.Failure? =
    runSuspendCatching {
      api.resetBudget(cloudFileId)
    }
    .fold(
      onSuccess = { null },
      onFailure = { e ->
        log.w(e) { "Failed resetting $cloudFileId on the server" }
        if (e is ResetRejectedException) {
          ResetSyncResult.Rejected(e.reason.reason)
        } else {
          @Suppress("RedundantQualifier") ResetSyncResult.Unreachable
        }
      },
    )
}

package aktual.budget.sync.domain

import aktual.api.client.BudgetSyncApi
import aktual.api.model.sync.EncryptMeta
import aktual.budget.model.BudgetId
import aktual.budget.model.SyncResponse
import aktual.core.model.KeyId
import okio.ByteString

internal class TestBudgetSyncApi : BudgetSyncApi {
  var keyId: KeyId? = null
  var keyFailure: Exception? = null
  var resetFailure: Exception? = null
  var onSync: () -> SyncResponse = { error("Unused") }
  val resets = mutableListOf<BudgetId>()

  override suspend fun syncBudget(requestBody: ByteString): SyncResponse = onSync()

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

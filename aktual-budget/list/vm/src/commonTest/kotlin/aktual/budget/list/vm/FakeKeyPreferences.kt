package aktual.budget.list.vm

import aktual.core.model.KeyId
import aktual.prefs.KeyPreferences
import kotlinx.coroutines.flow.Flow
import okio.ByteString

// Has either every key or none
internal class FakeKeyPreferences(private val hasKeys: Boolean = false) : KeyPreferences {
  override suspend fun contains(keyId: KeyId?): Boolean = hasKeys

  override suspend fun get(keyId: KeyId?): ByteString? = error("Unused")

  override suspend fun set(keyId: KeyId, value: ByteString) = error("Unused")

  override suspend fun delete(keyId: KeyId) = error("Unused")

  override fun asFlow(keyId: KeyId): Flow<ByteString?> = error("Unused")
}

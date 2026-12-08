package aktual.test

import aktual.prefs.NullablePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class InMemoryNullablePreference<T : Any>(override val default: T? = null) : NullablePreference<T> {
  private val state = MutableStateFlow(default)

  override suspend fun get(): T? = state.value

  override suspend fun set(value: T?) = state.update { value }

  override fun asFlow(): Flow<T?> = state
}

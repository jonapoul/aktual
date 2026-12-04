package aktual.core.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

/**
 * [stateIn], starting at [fallback] and going back to it if this flow fails, after passing the
 * failure to [onFailure].
 */
fun <T> Flow<T>.stateInCatching(
  scope: CoroutineScope,
  fallback: T,
  started: SharingStarted = SharingStarted.Eagerly,
  onFailure: (Throwable) -> Unit,
): StateFlow<T> = catch { e ->
  onFailure(e)
  emit(fallback)
}
  .stateIn(scope, started, fallback)

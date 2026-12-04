package aktual.core.utils

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** [flatMapLatest], emitting null for each null value instead of calling [transform]. */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T : Any, R> Flow<T?>.flatMapLatestNotNull(transform: suspend (T) -> Flow<R>): Flow<R?> =
  flatMapLatest { value ->
    if (value == null) flowOf(null) else transform(value)
  }

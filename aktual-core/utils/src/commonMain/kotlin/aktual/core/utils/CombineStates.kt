@file:Suppress("UNCHECKED_CAST")

package aktual.core.utils

import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * A [StateFlow] combining these ones, needing no scope or initial value. Like [mapState],
 * [transform] runs on every [StateFlow.value] read and every upstream emission, so keep it cheap
 * and pure.
 */
fun <T1, T2, R> combineStates(
  a: StateFlow<T1>,
  b: StateFlow<T2>,
  transform: (T1, T2) -> R,
): StateFlow<R> = CombinedStateFlow(listOf(a, b)) { v -> transform(v[0] as T1, v[1] as T2) }

/** See [combineStates]. */
fun <T1, T2, T3, R> combineStates(
  a: StateFlow<T1>,
  b: StateFlow<T2>,
  c: StateFlow<T3>,
  transform: (T1, T2, T3) -> R,
): StateFlow<R> =
  CombinedStateFlow(listOf(a, b, c)) { v -> transform(v[0] as T1, v[1] as T2, v[2] as T3) }

/** See [combineStates]. */
fun <T1, T2, T3, T4, R> combineStates(
  a: StateFlow<T1>,
  b: StateFlow<T2>,
  c: StateFlow<T3>,
  d: StateFlow<T4>,
  transform: (T1, T2, T3, T4) -> R,
): StateFlow<R> =
  CombinedStateFlow(listOf(a, b, c, d)) { v ->
    transform(v[0] as T1, v[1] as T2, v[2] as T3, v[3] as T4)
  }

/** See [combineStates]. */
fun <T1, T2, T3, T4, T5, R> combineStates(
  a: StateFlow<T1>,
  b: StateFlow<T2>,
  c: StateFlow<T3>,
  d: StateFlow<T4>,
  e: StateFlow<T5>,
  transform: (T1, T2, T3, T4, T5) -> R,
): StateFlow<R> =
  CombinedStateFlow(listOf(a, b, c, d, e)) { v ->
    transform(v[0] as T1, v[1] as T2, v[2] as T3, v[3] as T4, v[4] as T5)
  }

@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
private class CombinedStateFlow<R>(
  private val sources: List<StateFlow<Any?>>,
  private val transform: (List<Any?>) -> R,
) : StateFlow<R> {
  override val value: R
    get() = transform(sources.map { it.value })

  override val replayCache: List<R>
    get() = listOf(value)

  override suspend fun collect(collector: FlowCollector<R>): Nothing {
    combine(sources) { values -> transform(values.asList()) }
      .distinctUntilChanged()
      .collect(collector)
    awaitCancellation()
  }
}

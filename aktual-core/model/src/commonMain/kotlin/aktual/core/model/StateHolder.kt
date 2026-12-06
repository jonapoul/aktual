@file:OptIn(ExperimentalForInheritanceCoroutinesApi::class)

package aktual.core.model

import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

open class StateHolder<T>
private constructor(
  private val initialState: T,
  private val mutableState: MutableStateFlow<T>,
) : MutableStateFlow<T> by mutableState {
  constructor(initialState: T) : this(initialState, MutableStateFlow(initialState))

  open fun reset(): Unit = update { initialState }
}

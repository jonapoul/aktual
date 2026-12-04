package aktual.core.utils

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class StateInCatchingTest {
  private val source = MutableSharedFlow<Int>()
  private val flow = source.map { if (it < 0) error("Boom") else it }

  @Test
  fun `Emits the flow's values after the fallback`() = runTest {
    var failure: Throwable? = null
    flow
      .stateInCatching(backgroundScope, fallback = 0) { failure = it }
      .test {
        assertThat(awaitItem()).isEqualTo(0)
        this@runTest.runCurrent()
        source.emit(1)
        assertThat(awaitItem()).isEqualTo(1)
      }
    assertThat(failure).isNull()
  }

  @Test
  fun `Goes back to the fallback on failure`() = runTest {
    var failure: Throwable? = null
    flow
      .stateInCatching(backgroundScope, fallback = 0) { failure = it }
      .test {
        assertThat(awaitItem()).isEqualTo(0)
        this@runTest.runCurrent()
        source.emit(1)
        assertThat(awaitItem()).isEqualTo(1)
        source.emit(-1)
        assertThat(awaitItem()).isEqualTo(0)
      }
    assertThat(failure).isNotNull().isInstanceOf(IllegalStateException::class)
  }
}

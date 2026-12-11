package aktual.core.utils

import aktual.test.isEqualToList
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest

class CombineStatesTest {
  @Test
  fun `Value tracks the sources without collecting`() {
    val a = MutableStateFlow(1)
    val b = MutableStateFlow(2)
    val combined = combineStates(a, b) { x, y -> x + y }
    assertThat(combined.value).isEqualTo(3)

    a.update { 10 }
    assertThat(combined.value).isEqualTo(12)

    b.update { 20 }
    assertThat(combined.value).isEqualTo(30)
  }

  @Test
  fun `Emits only when the combined value changes`() = runTest {
    val a = MutableStateFlow(1)
    val b = MutableStateFlow(false)
    val c = MutableStateFlow("x")
    combineStates(a, b, c) { x, y, _ -> if (y) x else 0 }
      .test {
        assertThat(awaitItem()).isEqualTo(0)

        a.update { 2 }
        c.update { "y" }
        expectNoEvents()

        b.update { true }
        assertThat(awaitItem()).isEqualTo(2)
      }
  }

  @Test
  fun `Combines five sources`() {
    val sources = List(5) { MutableStateFlow(it) }
    val [a, b, c, d, e] = sources
    val combined = combineStates(a, b, c, d, e) { v, w, x, y, z -> listOf(v, w, x, y, z) }
    assertThat(combined.value).isEqualToList(0, 1, 2, 3, 4)

    e.update { 9 }
    assertThat(combined.value).isEqualToList(0, 1, 2, 3, 9)
  }
}

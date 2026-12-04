package aktual.core.utils

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest

class FlatMapLatestNotNullTest {
  @Test
  fun `Emits null for null values and transforms the rest`() = runTest {
    val source = MutableStateFlow<Int?>(null)
    source
      .flatMapLatestNotNull { flowOf("$it") }
      .test {
        assertThat(awaitItem()).isNull()

        source.update { 1 }
        assertThat(awaitItem()).isEqualTo("1")

        source.update { null }
        assertThat(awaitItem()).isNull()
      }
  }
}

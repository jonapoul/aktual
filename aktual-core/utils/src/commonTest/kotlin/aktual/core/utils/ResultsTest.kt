package aktual.core.utils

import aktual.test.isEqualToList
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFailure
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

class ResultsTest {
  @Test
  fun `Returns success with block result`() = runTest {
    assertThat(runSuspendCatching { 1 }).isSuccess().isEqualTo(1)
  }

  @Test
  fun `Returns failure with thrown exception`() = runTest {
    val e = IllegalStateException("x")
    assertThat(runSuspendCatching { throw e }).isFailure().isSameInstanceAs(e)
  }

  @Test
  fun `Rethrows cancellation`() = runTest {
    assertFailure { runSuspendCatching { throw CancellationException("x") } }
      .isInstanceOf<CancellationException>()
  }

  @Test
  fun `Rethrows non-exception throwables`() = runTest {
    assertFailure { runSuspendCatching { throw AssertionError("x") } }
      .isInstanceOf<AssertionError>()
  }

  @Test
  fun `Accepts a function reference`() = runTest {
    assertThat(runSuspendCatching(::yield)).isSuccess().isEqualTo(Unit)
  }

  @Test
  fun `Runs finally once on success`() {
    var count = 0
    val result = Result.success(1).finally { count++ }
    assertThat(count).isEqualTo(1)
    assertThat(result).isSuccess().isEqualTo(1)
  }

  @Test
  fun `Runs finally once on failure`() {
    val e = IllegalStateException("x")
    var count = 0
    val result = Result.failure<Int>(e).finally { count++ }
    assertThat(count).isEqualTo(1)
    assertThat(result).isFailure().isSameInstanceAs(e)
  }

  @Test
  fun `Runs callbacks in sequence on success`() = runTest {
    val results = mutableListOf<String>()
    runSuspendCatching { 123 }
      .onSuccess { results += "success" }
      .onFailure { results += "failure" }
      .finally { results += "finally" }
    assertThat(results).isEqualToList("success", "finally")
  }
}

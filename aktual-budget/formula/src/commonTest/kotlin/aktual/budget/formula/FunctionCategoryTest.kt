package aktual.budget.formula

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class FunctionCategoryTest {
  private val names = functionNames()

  @Test
  fun `Every category lists its functions by name`() {
    assertThat(names.keys.toList()).isEqualTo(FunctionCategory.entries)
    names.values.forEach { functions ->
      assertThat(functions).isNotEmpty()
      assertThat(functions).isEqualTo(functions.sorted())
    }
  }

  @Test
  fun `Functions are only in one category`() {
    val all = names.values.flatten()
    assertThat(all.distinct()).isEqualTo(all)
  }

  @Test
  fun `Every function exists upstream`() {
    assertThat(names.values.flatten() - UPSTREAM_FUNCTION_NAMES).isEmpty()
  }

  @Test
  fun `The evaluator knows exactly the listed functions`() = runTest {
    val known = UPSTREAM_FUNCTION_NAMES.filter { name ->
      (evaluate("=$name()") as? ErrorValue)?.reason != UnsupportedFunction
    }
    assertThat(known.toSet()).isEqualTo(names.values.flatten().toSet())
  }
}

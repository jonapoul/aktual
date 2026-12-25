package aktual.budget.formula

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

// Expected values come from running the same formulas through HyperFormula with upstream's config
class InfoFunctionsTest {
  @Test
  fun `ISEVEN checks for multiples of two`() = runTest {
    assertThat(evaluate("""=ISEVEN(10)""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=ISEVEN(-2)""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=ISEVEN(0)""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=ISEVEN(2.5)""")).isEqualTo(BooleanValue(false))
    assertThat(evaluate("""=ISEVEN("4")""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=ISEVEN("x")""")).isError(Value, NumberCoercion)
  }

  @Test
  fun `ISODD is false for negative numbers`() = runTest {
    assertThat(evaluate("""=ISODD(11)""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=ISODD(10)""")).isEqualTo(BooleanValue(false))
    assertThat(evaluate("""=ISODD(3.5)""")).isEqualTo(BooleanValue(false))
    assertThat(evaluate("""=ISODD(TRUE())""")).isEqualTo(BooleanValue(true))
    assertThat(evaluate("""=ISODD(-3)""")).isEqualTo(BooleanValue(false))
  }
}

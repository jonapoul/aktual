package aktual.budget.formula

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.random.Random
import kotlin.test.Test

// Checks the version iOS uses against the JVM's BigDecimal
class ExactToFixedTest {
  @Test
  fun `Matches the JVM for awkward numbers`() {
    val values =
      listOf(
        0.0,
        -0.0,
        0.5,
        1.5,
        2.5,
        1.005,
        1.045,
        0.615,
        9.995,
        99.5,
        999.999,
        0.1 + 0.2,
        1e20,
        123456789012345680000.0,
        999999999999999900000.0,
        1e21,
        1e-7,
        Double.MIN_VALUE,
      )
    for (value in values + values.map { -it }) check(value, digits = 0..20)
  }

  @Test
  fun `Matches the JVM for random numbers`() {
    val random = Random(seed = 1)
    repeat(times = 5_000) {
      val value = random.nextDouble(-1.0, 1.0) * listOf(1e-6, 1.0, 1e4, 1e12, 1e20).random(random)
      check(value, digits = 0..6)
    }
  }

  private fun check(value: Double, digits: IntRange) {
    for (d in digits) {
      assertThat(exactToFixed(value, d), "$value to $d").isEqualTo(jsToFixed(value, d))
    }
  }
}

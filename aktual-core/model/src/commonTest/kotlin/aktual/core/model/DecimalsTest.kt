package aktual.core.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class DecimalsTest {
  @Test
  fun `Double to fixed decimals`() {
    assertThat(1.5.toFixed(2)).isEqualTo("1.50")
    assertThat(0.125.toFixed(2)).isEqualTo("0.13")
    assertThat((-0.125).toFixed(2)).isEqualTo("-0.13")
    assertThat(1234567.89.toFixed(0)).isEqualTo("1234568")
  }

  @Test
  fun `Float rounds as it's written`() {
    assertThat(0.35f.toFixed(1)).isEqualTo("0.4")
    assertThat(100f.toFixed(1)).isEqualTo("100.0")
  }
}

package aktual.core.utils

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class CapitalizedTest {
  @Test
  fun `Capitalizes first character`() {
    assertThat("hello world".capitalized()).isEqualTo("Hello world")
  }

  @Test
  fun `Leaves capitalized and empty strings alone`() {
    assertThat("Hello".capitalized()).isEqualTo("Hello")
    assertThat("".capitalized()).isEqualTo("")
  }
}

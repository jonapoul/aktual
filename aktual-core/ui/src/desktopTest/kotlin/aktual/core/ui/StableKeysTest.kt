package aktual.core.ui

import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class StableKeysTest {
  private val keys = StableKeys<String>()

  @Test
  fun `Removing an item keeps the others' keys`() {
    keys.update(["a", "b", "c"])
    assertThat(keys.update(["a", "c"])).containsExactly(0, 2)
  }

  @Test
  fun `Adding an item gives it a new key`() {
    keys.update(["a", "b"])
    assertThat(keys.update(["x", "a", "b"])).containsExactly(2, 0, 1)
  }

  @Test
  fun `Editing an item in place keeps its key`() {
    keys.update(["a", "b", "c"])
    assertThat(keys.update(["a", "B", "c"])).containsExactly(0, 1, 2)
  }

  @Test
  fun `Equal items get distinct keys`() {
    assertThat(keys.update(["a", "a"])).containsExactly(0, 1)
    assertThat(keys.update(["a"])).containsExactly(0)
  }
}

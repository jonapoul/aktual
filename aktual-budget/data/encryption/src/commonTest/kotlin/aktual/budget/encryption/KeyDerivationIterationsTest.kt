package aktual.budget.encryption

import aktual.core.model.KeyDerivationAlgorithm
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class KeyDerivationIterationsTest {
  @Test
  fun `No settings uses legacy iterations`() {
    assertThat(keyDerivationIterations(algorithm = null, iterations = null))
      .isEqualTo(LEGACY_ITERATIONS)
  }

  @Test
  fun `Stored iterations`() {
    assertThat(keyDerivationIterations(Pbkdf2Sha512, iterations = 220_000)).isEqualTo(220_000)
  }

  @Test
  fun `Unknown algorithm`() {
    assertThat(keyDerivationIterations(KeyDerivationAlgorithm("argon2id"), iterations = 220_000))
      .isNull()
  }

  @Test
  fun `Missing iterations`() {
    assertThat(keyDerivationIterations(Pbkdf2Sha512, iterations = null)).isNull()
  }

  @Test
  fun `Iterations out of bounds`() {
    assertThat(keyDerivationIterations(Pbkdf2Sha512, iterations = 9_999)).isNull()
    assertThat(keyDerivationIterations(Pbkdf2Sha512, iterations = 10_000_001)).isNull()
  }
}

package aktual.core.openid

import aktual.core.model.Token
import app.cash.burst.Burst
import app.cash.burst.burstValues
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

@Burst
class IosOpenIdRedirectsTest {
  private val redirects = IosOpenIdRedirects()

  @Test
  fun `Emit token from redirect`() = runTest {
    redirects.tokens.test {
      assertThat(redirects.onUrl("actualbudget://localhost/openid-cb?token=abc%2D123")).isTrue()
      assertThat(awaitItem()).isEqualTo(Token("abc-123"))
    }
  }

  @Test
  fun `Ignore other URLs`(
    url: String =
      burstValues(
        "https://localhost/openid-cb?token=abc",
        "actualbudget://elsewhere/openid-cb?token=abc",
        "actualbudget://localhost/other?token=abc",
        "actualbudget://localhost/openid-cb?token=",
        "actualbudget://localhost/openid-cb",
      ),
  ) = runTest {
    redirects.tokens.test {
      assertThat(redirects.onUrl(url)).isFalse()
      expectNoEvents()
    }
  }
}

package aktual.core.openid

import aktual.core.model.Token
import android.content.Intent
import android.net.Uri
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AndroidOpenIdRedirectsTest {
  private val redirects = AndroidOpenIdRedirects()

  // Accepted by isValidRedirectUrl in upstream's packages/sync-server/src/accounts/openid.test.ts
  // (actualbudget/actual#9897)
  @Test
  fun `Return URL uses the scheme the server allows`() = runTest {
    assertThat(redirects.returnUrl()).isEqualTo("actualbudget://localhost")
  }

  @Test
  fun `Passes on the token from the callback`() = runTest {
    redirects.tokens.test {
      redirects.onIntent(intent("${redirects.returnUrl()}/openid-cb?token=abc-123"))
      assertThat(awaitItem()).isEqualTo(Token("abc-123"))
    }
  }

  @Test
  fun `Ignores other intents`() = runTest {
    redirects.tokens.test {
      redirects.onIntent(null)
      redirects.onIntent(Intent(Intent.ACTION_MAIN))
      redirects.onIntent(intent("https://localhost/openid-cb?token=abc-123"))
      redirects.onIntent(intent("actualbudget://other/openid-cb?token=abc-123"))
      redirects.onIntent(intent("actualbudget://localhost/other?token=abc-123"))
      redirects.onIntent(intent("actualbudget://localhost/openid-cb"))
      redirects.onIntent(intent("actualbudget://localhost/openid-cb?token="))
      expectNoEvents()
    }
  }

  private fun intent(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))
}

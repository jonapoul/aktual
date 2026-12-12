package aktual.api.client

import aktual.api.model.account.LoginRequest
import aktual.core.model.AktualJson
import aktual.core.model.Password
import aktual.test.AccountResponses
import aktual.test.CoMockEngineInterceptor
import aktual.test.latestRequest
import aktual.test.respondJson
import aktual.test.testHttpClient
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class AccountApiTest {
  @InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  private val api =
    AccountApiImpl(client = testHttpClient(mockEngine, AktualJson), serverUrl = SERVER_URL)

  @Test
  fun `Header login sends raw password`() = runTest {
    mockEngine += { respondJson(AccountResponses.LOGIN_SUCCESS_200) }

    api.login(LoginRequest.Header(), Password("P@ssw0rd!"))

    val request = mockEngine.latestRequest()
    assertThat(request.headers[AktualHeaders.PASSWORD]).isEqualTo("P@ssw0rd!")
  }
}

package aktual.api.client

import aktual.api.model.health.GetHealthResponse
import aktual.test.CoMockEngineInterceptor
import aktual.test.HealthResponses
import aktual.test.respondJson
import aktual.test.testHttpClient
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class HealthApiTest {
  @InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  private val healthApi = HealthApiImpl(testHttpClient(mockEngine), SERVER_URL)

  @Test
  fun `Get health successfully`() = runTest {
    mockEngine += { respondJson(HealthResponses.HEALTH_SUCCESS_200) }
    assertThat(healthApi.getHealth()).isEqualTo(GetHealthResponse(status = "UP"))
  }
}

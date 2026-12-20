package aktual.api

import aktual.api.client.HealthApiImpl
import aktual.api.client.SERVER_URL
import aktual.apilog.ApiCall
import aktual.test.CoMockEngineInterceptor
import aktual.test.FakeApiCallRecorder
import aktual.test.HealthResponses
import aktual.test.respondJson
import aktual.test.testHttpClient
import app.cash.burst.InterceptTest
import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.prop
import assertk.assertions.single
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class ClientTest {
  @InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  @Test
  fun `Records calls`() = runTest {
    val recorder = FakeApiCallRecorder()
    val healthApi = HealthApiImpl(testHttpClient(mockEngine, recorder = recorder), SERVER_URL)
    mockEngine += { respondJson(HealthResponses.HEALTH_SUCCESS_200) }

    healthApi.getHealth()

    assertThat(recorder.calls).single().all {
      prop(ApiCall::endpoint).isEqualTo("/health")
      prop(ApiCall::outcome).isEqualTo(Success)
    }
  }
}

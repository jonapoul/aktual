package aktual.api.client

import aktual.api.model.base.Build
import aktual.api.model.base.InfoResponse
import aktual.test.BaseResponses
import aktual.test.CoMockEngineInterceptor
import aktual.test.assertFailsWith
import aktual.test.isEqualToMap
import aktual.test.latestRequestHeaders
import aktual.test.latestRequestUrl
import aktual.test.respondJson
import aktual.test.testHttpClient
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.ClientRequestException
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class BaseApiTest {
  @InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  private val baseApi = BaseApiImpl(testHttpClient(mockEngine), SERVER_URL)

  @Test
  fun `Fetch info request format`() = runTest {
    mockEngine += { respondJson(BaseResponses.INFO_SUCCESS_200) }
    baseApi.fetchInfo()

    assertThat(mockEngine.latestRequestUrl()).isEqualTo("https://test.server.com/info")

    assertThat(mockEngine.latestRequestHeaders())
      .isEqualToMap("Accept" to listOf("application/json"))
  }

  @Test
  fun `Fetch info success response`() = runTest {
    // given
    mockEngine += { respondJson(BaseResponses.INFO_SUCCESS_200) }

    // when
    val response = baseApi.fetchInfo()

    // then
    assertThat(response)
      .isEqualTo(
        InfoResponse(
          build =
            Build(
              name = "@actual-app/sync-server",
              description = "actual syncing server",
              version = "25.7.1",
            ),
        ),
      )
  }

  @Test
  fun `Fetch info failure response`() = runTest {
    // given
    mockEngine += { respondError(BadRequest) }

    // when
    assertFailsWith<ClientRequestException> { baseApi.fetchInfo() }
  }
}

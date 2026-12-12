package aktual.theme

import aktual.api.client.ThemeApiImpl
import aktual.test.CoMockEngineInterceptor
import aktual.test.ThemeResponses
import aktual.test.latestRequest
import aktual.test.respondJson
import aktual.test.testHttpClient
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isDataClassEqualTo
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.respond
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class ColorsApiImplTest {
  @InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  private val themeApi = ThemeApiImpl(testHttpClient(mockEngine, ThemeJson))

  @Test
  fun `Fetch CSS and parse as theme`() = runTest {
    // given
    mockEngine += { respond(ThemeResponses.CUSTOM_THEME_200) }

    // when
    val response = themeApi.fetchTheme(ShadesOfCoffeeThemeSummary)

    // then
    assertThat(response).isDataClassEqualTo(ShadesOfCoffeeTheme)
    with(mockEngine.latestRequest()) {
      assertThat(method).isEqualTo(Get)
      assertThat(url.toString())
        .isEqualTo(
          "https://raw.githubusercontent.com/Juulz/shades-of-coffee/refs/heads/main/actual.css",
        )
    }
  }

  @Test
  fun `Fetch catalog`() = runTest {
    // given
    mockEngine += { respondJson(ThemeResponses.CUSTOM_THEME_CATALOG_200) }

    // when
    val response = themeApi.fetchCatalog()

    // then
    assertThat(response).contains(ShadesOfCoffeeThemeSummary)
    with(mockEngine.latestRequest()) {
      assertThat(method).isEqualTo(Get)
      assertThat(url.toString())
        .isEqualTo(
          "https://raw.githubusercontent.com/actualbudget/actual/master/packages/desktop-client/" +
            "src/data/customThemeCatalog.json",
        )
    }
  }
}

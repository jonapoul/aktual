package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.client.AccountApiImpl
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.AccountResponses
import aktual.test.CoMockEngineInterceptor
import aktual.test.FakeAccountApi
import aktual.test.FakeRunLevelController
import aktual.test.TestCoroutineContexts
import aktual.test.buildPreferences
import aktual.test.respondJson
import aktual.test.testHttpClient
import aktual.test.unconfinedDispatcher
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.prop
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.IOException

internal class ServerBootstrapperTest {
  @InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  private val runLevelController = FakeRunLevelController()
  private lateinit var preferences: AppPreferences

  @Test
  fun `Sets the password and logs in`() = runTest {
    mockEngine += { request ->
      assertThat(request.url.encodedPath).isEqualTo("/account/bootstrap")
      assertThat(request.body)
        .isInstanceOf<TextContent>()
        .prop(TextContent::text)
        .transform { it.filterNot(Char::isWhitespace) }
        .isEqualTo("""{"password":"new"}""")
      respondJson(AccountResponses.BOOTSTRAP_SUCCESS_200)
    }

    assertThat(submit()).isNull()
    assertThat(preferences.token.get()).isEqualTo(TOKEN)
    assertThat(runLevelController.logins).containsExactly(TOKEN)
  }

  @Test
  fun `Already set up`() = runTest {
    enqueueFailure(AccountResponses.BOOTSTRAP_ALREADY_400, BadRequest)

    assertThat(submit()).isEqualTo(AlreadyBootstrapped)
    assertThat(preferences.token.get()).isNull()
    assertThat(runLevelController.logins).isEmpty()
  }

  @Test
  fun `Rejected password`() = runTest {
    enqueueFailure("""{ "status": "error", "reason": "invalid-password" }""", BadRequest)

    assertThat(submit()).isEqualTo(InvalidPassword)
  }

  @Test
  fun `Too many attempts`() = runTest {
    enqueueFailure("""{ "status": "error", "reason": "too-many-requests" }""", TooManyRequests)

    assertThat(submit()).isEqualTo(TooManyRequests)
  }

  @Test
  fun `Unknown server failure`() = runTest {
    enqueueFailure("""{ "status": "error", "reason": "something" }""", InternalServerError)

    assertThat(submit()).isEqualTo(OtherFailure)
  }

  @Test
  fun `Failure that isn't from Actual`() = runTest {
    mockEngine += { respond("<html>Bad gateway</html>", BadGateway) }

    assertThat(submit()).isEqualTo(OtherFailure)
  }

  @Test
  fun `Network failure`() = runTest {
    val accountApi = FakeAccountApi(bootstrap = { throw IOException("broken") })

    assertThat(submit(accountApi)).isEqualTo(NetworkFailure)
  }

  private fun enqueueFailure(body: String, status: HttpStatusCode) {
    mockEngine += { respondJson(body, status) }
  }

  private suspend fun TestScope.submit(
    accountApi: AccountApi =
      AccountApiImpl(
        client = testHttpClient(mockEngine),
        serverUrl = ServerUrl(Https, "website.com"),
      ),
  ): BootstrapState.Failure? {
    val contexts = TestCoroutineContexts(unconfinedDispatcher)
    preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val loginRequester =
      LoginRequesterImpl(
        accountApi = accountApi,
        contexts = contexts,
        preferences = preferences,
        runLevelController = runLevelController,
        openIdRedirects = FakeOpenIdRedirects,
      )
    return ServerBootstrapperImpl(accountApi, loginRequester, contexts).submit(Password("new"))
  }

  private companion object {
    val TOKEN = Token("92af386a-f727-431b-963a-f8cac5285878")
  }
}

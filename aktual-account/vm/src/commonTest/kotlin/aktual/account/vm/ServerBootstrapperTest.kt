package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.client.AccountApiImpl
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.di.RunLevelController
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.AccountResponses
import aktual.test.TestCoroutineContexts
import aktual.test.buildPreferences
import aktual.test.emptyMockEngine
import aktual.test.respondJson
import aktual.test.testHttpClient
import aktual.test.unconfinedDispatcher
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.prop
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class ServerBootstrapperTest {
  private val runLevelController = mockk<RunLevelController>(relaxed = true)
  private lateinit var mockEngine: MockEngine.Queue
  private lateinit var preferences: AppPreferences

  @BeforeTest
  fun before() {
    mockEngine = emptyMockEngine()
  }

  @AfterTest
  fun after() {
    mockEngine.close()
  }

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
    verify { runLevelController.onLoggedIn(TOKEN) }
  }

  @Test
  fun `Already set up`() = runTest {
    enqueueFailure(AccountResponses.BOOTSTRAP_ALREADY_400, BadRequest)

    assertThat(submit()).isEqualTo(AlreadyBootstrapped)
    assertThat(preferences.token.get()).isNull()
    verify(exactly = 0) { runLevelController.onLoggedIn(any()) }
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
    val accountApi = mockk<AccountApi> { coEvery { bootstrap(any()) } throws IOException("broken") }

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
      LoginRequester(
        accountApi = accountApi,
        contexts = contexts,
        preferences = preferences,
        runLevelController = runLevelController,
        openIdRedirects = mockk(),
      )
    return ServerBootstrapper(accountApi, loginRequester, contexts).submit(Password("new"))
  }

  private companion object {
    val TOKEN = Token("92af386a-f727-431b-963a-f8cac5285878")
  }
}

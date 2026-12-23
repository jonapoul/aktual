package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.client.AccountApiImpl
import aktual.api.model.account.LoginRequest
import aktual.api.model.account.NeedsBootstrapResponse
import aktual.core.model.AvailableLoginMethod
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.utils.OpenIdRedirects
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.AccountResponses
import aktual.test.MockEngineInterceptor
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmission
import aktual.test.buildPreferences
import aktual.test.respondJson
import aktual.test.testHttpClient
import aktual.test.unconfinedDispatcher
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.prop
import io.ktor.http.content.TextContent
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import kotlin.test.Test
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class LoginRequesterTest {
  @InterceptTest val mockEngineInterceptor = MockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  private val accountApi =
    AccountApiImpl(client = testHttpClient(mockEngine), serverUrl = EXAMPLE_URL)
  private lateinit var loginRequester: LoginRequester
  private lateinit var preferences: AppPreferences

  private fun runRequesterTest(
    accountApi: AccountApi = this@LoginRequesterTest.accountApi,
    action: suspend TestScope.() -> Unit,
  ) = runTest {
    val dispatcher = unconfinedDispatcher
    val dataStore = buildPreferences(dispatcher)
    preferences = AppPreferencesImpl(dataStore)

    loginRequester =
      LoginRequester(
        accountApi = accountApi,
        contexts = TestCoroutineContexts(dispatcher),
        preferences = preferences,
        runLevelController = mockk(relaxed = true),
        openIdRedirects = FakeOpenIdRedirects,
      )
    action()
  }

  @Test
  fun `Successful call`() = runRequesterTest {

    // Given a URL is set
    preferences.serverUrl.set(EXAMPLE_URL)

    preferences.token.asFlow().test {
      assertThatNextEmission().isNull()

      // When we log in with a successful response
      val body = """{ "status": "ok", "data": { "token": "${EXAMPLE_TOKEN.value}" } } """
      mockEngine += { respondJson(body) }
      val result = loginRequester.logIn(EXAMPLE_PASSWORD)

      // Then a success response was parsed, and the token was stored in prefs
      assertThat(result).isInstanceOf<LoginResult.Success>()
      assertThatNextEmission().isEqualTo(EXAMPLE_TOKEN)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Network error`() =
    runRequesterTest(
      // Given a mock API throws a network error when called
      accountApi =
        mockk { coEvery { login(any<LoginRequest.Password>()) } throws IOException(ERROR_MESSAGE) },
    ) {
      // When we log in
      val result = loginRequester.logIn(EXAMPLE_PASSWORD)

      // Then we get a failure result
      assertThat(result).isEqualTo(LoginResult.NetworkFailure(ERROR_MESSAGE))
    }

  @Test
  fun `Invalid password`() = runRequesterTest {

    // Given a URL is set
    preferences.serverUrl.set(EXAMPLE_URL)

    // When we log in with a successful response, but a null token
    val body =
      """
      {
        "status": "ok",
        "data": { "token": null }
      }
      """
        .trimIndent()
    mockEngine += { respondJson(body) }
    val result = loginRequester.logIn(EXAMPLE_PASSWORD)

    // Then a success result was parsed, and the token was stored in prefs
    assertThat(result).isEqualTo(InvalidPassword)
  }

  @Test
  fun `HTTP failure with token expired`() = runRequesterTest {

    // Given a URL is set
    preferences.serverUrl.set(EXAMPLE_URL)

    // When we log in with a token-expired error response
    val body =
      """
      {
        "status": "error",
        "reason": "token-expired"
      }
      """
        .trimIndent()
    mockEngine += { respondJson(body, Unauthorized) }
    val result = loginRequester.logIn(EXAMPLE_PASSWORD)

    // Then we get a token expired result
    assertThat(result).isEqualTo(TokenExpired)
  }

  @Test
  fun `HTTP failure with other reason`() = runRequesterTest {

    // Given a URL is set
    preferences.serverUrl.set(EXAMPLE_URL)

    // When we log in with an error response
    val body =
      """
      {
        "status": "error",
        "reason": "some-error"
      }
      """
        .trimIndent()
    mockEngine += { respondJson(body, InternalServerError) }
    val result = loginRequester.logIn(EXAMPLE_PASSWORD)

    // Then we get an other failure result with the reason
    assertThat(result).isEqualTo(LoginResult.OtherFailure("some-error"))
  }

  @Test
  fun `Valid API key`() = runRequesterTest {
    preferences.serverUrl.set(EXAMPLE_URL)

    preferences.token.asFlow().test {
      assertThatNextEmission().isNull()

      // When the server validates the key
      val body = """{ "status": "ok", "data": { "validated": true, "loginMethod": "api-key" } }"""
      mockEngine += { request ->
        assertThat(request.method).isEqualTo(Get)
        assertThat(request.headers["X-ACTUAL-TOKEN"]).isEqualTo(EXAMPLE_API_KEY.value)
        respondJson(body)
      }
      val result = loginRequester.logIn(EXAMPLE_API_KEY)

      // Then the key is stored as the token
      assertThat(result).isEqualTo(LoginResult.Success(EXAMPLE_API_KEY))
      assertThatNextEmission().isEqualTo(EXAMPLE_API_KEY)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Invalid API key`() = runRequesterTest {
    preferences.serverUrl.set(EXAMPLE_URL)

    // When the server rejects the key
    val body = """{ "status": "error", "reason": "unauthorized" }"""
    mockEngine += { respondJson(body, Unauthorized) }
    val result = loginRequester.logIn(EXAMPLE_API_KEY)

    // Then we get an invalid key result, and nothing is stored
    assertThat(result).isEqualTo(InvalidApiKey)
    assertThat(preferences.token.get()).isNull()
  }

  @Test
  fun `OpenID login sends the app's return URL`() = runRequesterTest {
    preferences.serverUrl.set(EXAMPLE_URL)

    val body = """{ "status": "ok", "data": { "returnUrl": "https://sso.example.com/auth" } }"""
    mockEngine += { request ->
      assertThat(request.body)
        .isInstanceOf<TextContent>()
        .prop(TextContent::text)
        .contains("aktual.test://localhost")
      respondJson(body)
    }
    val result = loginRequester.logIn(EXAMPLE_PASSWORD, loginMethod = OpenId)

    assertThat(result).isEqualTo(LoginResult.Redirect("https://sso.example.com/auth"))
  }

  @Test
  fun `Rejected OpenID token has expired`() = runRequesterTest {
    preferences.serverUrl.set(EXAMPLE_URL)

    val body = """{ "status": "error", "reason": "unauthorized" }"""
    mockEngine += { respondJson(body, Unauthorized) }
    val result = loginRequester.logIn(EXAMPLE_TOKEN)

    assertThat(result).isEqualTo(TokenExpired)
    assertThat(preferences.token.get()).isNull()
  }

  // Codes from upstream's packages/sync-server/src/accounts/openid.test.ts and
  // packages/desktop-client/src/components/manager/subscribe/Login.tsx (actualbudget/actual#10016)
  @Test
  fun `Failed OpenID logins say why`() = runRequesterTest {
    preferences.serverUrl.set(EXAMPLE_URL)
    val expected =
      mapOf(
        "openid-provider-unreachable" to LoginResult.OpenIdProviderUnreachable,
        "openid-setup-failed" to LoginResult.OpenIdSetupFailed,
        "openid-not-configured" to LoginResult.OpenIdNotConfigured,
        "configuration-error" to LoginResult.InvalidConfiguration,
        "invalid-return-url" to LoginResult.InvalidReturnUrl,
        "Invalid redirect URL" to LoginResult.InvalidReturnUrl,
        "something-new" to LoginResult.OtherFailure("something-new"),
      )

    for ([reason, result] in expected) {
      mockEngine += {
        respondJson("""{ "status": "error", "reason": "$reason" }""", BadRequest)
      }

      assertThat(loginRequester.logIn(EXAMPLE_PASSWORD, OpenId), reason).isEqualTo(result)
      assertThat(preferences.token.get()).isNull()
    }
  }

  // Ported from upstream's packages/sync-server/src/app-account.test.js (actualbudget/actual#9875)
  @Test
  fun `Password and header logins are refused when OpenID is enforced`() = runRequesterTest {
    preferences.serverUrl.set(EXAMPLE_URL)

    for (method in listOf(LoginMethod.Password, LoginMethod.Header)) {
      mockEngine += { respondJson(AccountResponses.LOGIN_OPENID_ENFORCED_400, BadRequest) }

      assertThat(loginRequester.logIn(EXAMPLE_PASSWORD, method)).isEqualTo(OpenIdEnforced)
      assertThat(preferences.token.get()).isNull()
    }
  }

  // Ported from upstream's packages/sync-server/src/accounts/openid.test.ts
  // (actualbudget/actual#9875)
  @Test
  fun `First OpenID login needs a password that the login methods hide`() = runRequesterTest {
    mockEngine += { request ->
      assertThat(request.url.encodedPath).isEqualTo("/admin/owner-created/")
      respondJson("false")
    }
    mockEngine += { request ->
      assertThat(request.url.encodedPath).isEqualTo("/account/needs-bootstrap")
      respondJson(AccountResponses.NEEDS_BOOTSTRAP_OPENID_ENFORCED_200)
    }

    assertThat(loginRequester.openIdFirstLogin()).isEqualTo(FirstWithPassword)
  }

  @Test
  fun `First OpenID login doesn't need a password if the server says so`() =
    runRequesterTest(accountApi = firstLoginApi(needsPassword = false, PASSWORD_METHOD)) {
      assertThat(loginRequester.openIdFirstLogin()).isEqualTo(First)
    }

  @Test
  fun `Older servers need a password if they list password login`() =
    runRequesterTest(
      accountApi = firstLoginApi(needsPassword = null, PASSWORD_METHOD, OPENID_METHOD),
    ) {
      assertThat(loginRequester.openIdFirstLogin()).isEqualTo(FirstWithPassword)
    }

  @Test
  fun `Older servers don't need a password if they don't list password login`() =
    runRequesterTest(accountApi = firstLoginApi(needsPassword = null, OPENID_METHOD)) {
      assertThat(loginRequester.openIdFirstLogin()).isEqualTo(First)
    }

  @Test
  fun `OpenID login once there's an owner`() = runRequesterTest {
    mockEngine += { respondJson("true") }

    assertThat(loginRequester.openIdFirstLogin()).isEqualTo(NotFirst)
  }

  @Test
  fun `Owner check fails`() =
    runRequesterTest(
      accountApi = mockk { coEvery { ownerCreated() } throws IOException(ERROR_MESSAGE) },
    ) {
      assertThat(loginRequester.openIdFirstLogin()).isEqualTo(CheckFailed)
    }

  @Test
  fun `Password check fails`() =
    runRequesterTest(
      accountApi =
        mockk {
          coEvery { ownerCreated() } returns false
          coEvery { needsBootstrap() } throws IOException(ERROR_MESSAGE)
        },
    ) {
      assertThat(loginRequester.openIdFirstLogin()).isEqualTo(CheckFailed)
    }

  @Test
  fun `API key network error`() =
    runRequesterTest(
      accountApi = mockk { coEvery { validate(any()) } throws IOException(ERROR_MESSAGE) },
    ) {
      val result = loginRequester.logIn(EXAMPLE_API_KEY)

      assertThat(result).isEqualTo(LoginResult.NetworkFailure(ERROR_MESSAGE))
    }

  private fun firstLoginApi(
    needsPassword: Boolean?,
    vararg methods: AvailableLoginMethod,
  ): AccountApi = mockk {
    coEvery { ownerCreated() } returns false
    coEvery { needsBootstrap() } returns
      NeedsBootstrapResponse.Success(
        NeedsBootstrapResponse.Data(
          bootstrapped = true,
          loginMethod = OpenId,
          availableLoginMethods = methods.toList(),
          firstOpenIdLoginNeedsPassword = needsPassword,
        ),
      )
  }

  private object FakeOpenIdRedirects : OpenIdRedirects {
    override val tokens = emptyFlow<Token>()

    override suspend fun returnUrl() = "aktual.test://localhost"
  }

  private companion object {
    const val ERROR_MESSAGE = "something broke"
    val EXAMPLE_API_KEY = Token(value = "actual_abc123")
    val EXAMPLE_PASSWORD = Password(value = "P@ssw0rd")
    val EXAMPLE_TOKEN = Token(value = "abc123")
    val EXAMPLE_URL = ServerUrl(Https, "website.com")
    val PASSWORD_METHOD = AvailableLoginMethod(LoginMethod.Password, "Password", isActive = true)
    val OPENID_METHOD = AvailableLoginMethod(OpenId, "OpenID", isActive = false)
  }
}

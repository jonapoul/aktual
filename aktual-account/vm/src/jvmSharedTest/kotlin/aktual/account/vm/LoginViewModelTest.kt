package aktual.account.vm

import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.AvailableLoginMethod
import aktual.core.model.Token
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.TestBuildConfig
import aktual.test.assertThatNextEmission
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.isEqualToList
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class LoginViewModelTest {
  // real
  private lateinit var preferences: AppPreferences
  private lateinit var viewModel: LoginViewModel
  private lateinit var versionsStateHolder: AktualVersionsStateHolder

  // mock
  private lateinit var loginRequester: LoginRequester

  private fun runLoginTest(
    configure: LoginRequester.() -> Unit = {},
    action: suspend TestScope.() -> Unit,
  ) = runTest {
    val prefs = buildPreferences(unconfinedDispatcher)
    preferences = AppPreferencesImpl(prefs)
    versionsStateHolder = AktualVersionsStateHolder(TestBuildConfig)
    loginRequester = mockk<LoginRequester>(relaxed = true).apply(configure)
    viewModel =
      LoginViewModel(
        versionsStateHolder = versionsStateHolder,
        loginRequester = loginRequester,
        preferences = preferences,
        buildConfig = TestBuildConfig.copy(defaultPassword = Empty),
        viewModelContext = viewModelContext,
      )
    action()
  }

  @Test
  fun `Enter password`() = runLoginTest {
    viewModel.enteredPassword.test {
      assertThatNextEmission().transform { it.value }.isEmpty()

      viewModel.onEnterPassword(password = "hello world")
      assertThat(awaitItem().value).isEqualTo("hello world")

      viewModel.clearState()
      assertThat(awaitItem().value).isEmpty()

      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Shows a failure when the OpenID token is rejected`() =
    runLoginTest(
      configure = {
        every { openIdTokens } returns flowOf(OPENID_TOKEN)
        coEvery { logIn(OPENID_TOKEN) } returns TokenExpired
      },
    ) {
      viewModel.loginFailure.test {
        assertThat(awaitItem()).isNull()
        assertThat(awaitItem()).isEqualTo(TokenExpired)
      }
      coVerify { loginRequester.logIn(OPENID_TOKEN) }
    }

  @Test
  fun `Signing in with invalid password`() = runLoginTest {
    combine(viewModel.loginFailure, viewModel.isLoading, ::Pair).distinctUntilChanged().test {
      // Initially not loading or failed
      val [failure1, loading1] = awaitItem()
      assertThat(failure1).isNull()
      assertThat(loading1).isFalse()

      // When we make the failing request
      coEvery { loginRequester.logIn(any(), any()) } returns InvalidPassword
      viewModel.onEnterPassword("password")
      viewModel.onClickSignIn()

      // Then we're loading but not failed
      val [failure2, loading2] = awaitItem()
      assertThat(failure2).isNull()
      assertThat(loading2).isTrue()

      // Then not loading
      val [failure3, loading3] = awaitItem()
      assertThat(failure3).isNull()
      assertThat(loading3).isFalse()

      // Then failed
      val [failure4, loading4] = awaitItem()
      assertThat(failure4).isEqualTo(InvalidPassword)
      assertThat(loading4).isFalse()

      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Signing in with token expired`() = runLoginTest {
    combine(viewModel.loginFailure, viewModel.isLoading, ::Pair).distinctUntilChanged().test {
      // Initially not loading or failed
      val [failure1, loading1] = awaitItem()
      assertThat(failure1).isNull()
      assertThat(loading1).isFalse()

      // When we make the failing request
      coEvery { loginRequester.logIn(any(), any()) } returns TokenExpired
      viewModel.onEnterPassword("password")
      viewModel.onClickSignIn()

      // Then we're loading but not failed
      val [failure2, loading2] = awaitItem()
      assertThat(failure2).isNull()
      assertThat(loading2).isTrue()

      // Then not loading
      val [failure3, loading3] = awaitItem()
      assertThat(failure3).isNull()
      assertThat(loading3).isFalse()

      // Then failed with token expired
      val [failure4, loading4] = awaitItem()
      assertThat(failure4).isEqualTo(TokenExpired)
      assertThat(loading4).isFalse()

      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Unknown login methods are filtered out`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns
      listOf(
        AvailableLoginMethod(method = Unknown, displayName = "SAML", isActive = true),
        AvailableLoginMethod(method = Header, displayName = "Header", isActive = true),
      )

    viewModel.loginMethods.test {
      assertThat(awaitItem()).isEmpty()
      assertThat(awaitItem()).isEqualToList(Header, ApiKey)
      cancelAndIgnoreRemainingEvents()
    }

    viewModel.selectedLoginMethod.test {
      assertThat(awaitItem()).isEqualTo(Header)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `API key is offered alongside password when the server lists no methods`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns emptyList()

    viewModel.loginMethods.test {
      assertThat(awaitItem()).isEmpty()
      assertThat(awaitItem()).isEqualToList(Password, ApiKey)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Server is connected when login methods load`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns emptyList()

    viewModel.serverStatus.test {
      assertThat(awaitItem()).isEqualTo(Checking)
      assertThat(awaitItem()).isEqualTo(Connected)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Server is unreachable when login methods fail, and retrying connects`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns null

    viewModel.serverStatus.test {
      assertThat(awaitItem()).isEqualTo(Checking)
      assertThat(awaitItem()).isEqualTo(Unreachable)

      coEvery { loginRequester.fetchLoginMethods() } returns emptyList()
      viewModel.retryConnection()
      assertThat(awaitItem()).isEqualTo(Checking)
      assertThat(awaitItem()).isEqualTo(Connected)
      cancelAndIgnoreRemainingEvents()
    }

    viewModel.loginMethods.test {
      assertThat(awaitItem()).isEqualToList(Password, ApiKey)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Retrying keeps the method the user picked`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns null

    viewModel.serverStatus.test {
      assertThat(awaitItem()).isEqualTo(Checking)
      assertThat(awaitItem()).isEqualTo(Unreachable)

      viewModel.onSelectLoginMethod(ApiKey)
      coEvery { loginRequester.fetchLoginMethods() } returns
        listOf(AvailableLoginMethod(method = Password, displayName = "Password", isActive = true))
      viewModel.retryConnection()
      assertThat(awaitItem()).isEqualTo(Checking)
      assertThat(awaitItem()).isEqualTo(Connected)
      cancelAndIgnoreRemainingEvents()
    }

    viewModel.selectedLoginMethod.test {
      assertThat(awaitItem()).isEqualTo(ApiKey)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Waits for the browser after an OpenID redirect, until cancelled`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns listOf(OPENID_METHOD)
    coEvery { loginRequester.openIdFirstLogin() } returns NotFirst
    coEvery { loginRequester.logIn(any(), OpenId) } returns LoginResult.Redirect(REDIRECT_URL)

    viewModel.openIdFirstLogin.test {
      assertThatNextEmissionIsEqualTo(Checking)
      assertThatNextEmissionIsEqualTo(NotFirst)
    }

    viewModel.openIdRedirectUrl.test {
      assertThat(awaitItem()).isNull()

      viewModel.onSelectLoginMethod(OpenId)
      viewModel.onClickSignIn()
      assertThat(awaitItem()).isEqualTo(REDIRECT_URL)

      viewModel.onCancelOpenId()
      assertThat(awaitItem()).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  // Ported from upstream's packages/desktop-client/src/components/manager/subscribe/Login.tsx
  // (actualbudget/actual#9875)
  @Test
  fun `OpenID sign-in waits for the first login check, which can be retried`() = runLoginTest {
    coEvery { loginRequester.fetchLoginMethods() } returns listOf(OPENID_METHOD)
    coEvery { loginRequester.openIdFirstLogin() } returns CheckFailed

    viewModel.openIdFirstLogin.test {
      assertThatNextEmissionIsEqualTo(Checking)
      viewModel.onClickSignIn(OpenId)
      assertThatNextEmissionIsEqualTo(CheckFailed)
      viewModel.onClickSignIn(OpenId)

      coEvery { loginRequester.openIdFirstLogin() } returns FirstWithPassword
      viewModel.retryOpenIdCheck()
      assertThatNextEmissionIsEqualTo(Checking)
      assertThatNextEmissionIsEqualTo(FirstWithPassword)
      viewModel.onClickSignIn(OpenId)
    }

    // Still no password entered
    viewModel.isLoading.test { assertThatNextEmissionIsEqualTo(false) }
    coVerify(exactly = 0) { loginRequester.logIn(any(), any()) }

    viewModel.isLoading.test {
      assertThatNextEmissionIsEqualTo(false)
      viewModel.onEnterPassword("password")
      viewModel.onClickSignIn(OpenId)
      assertThatNextEmissionIsEqualTo(true)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Needs bootstrapping if the server has no login methods`() =
    runLoginTest(configure = { coEvery { fetchLoginMethods() } returns emptyList() }) {
      viewModel.needsBootstrap.test {
        assertThatNextEmissionIsEqualTo(false)
        assertThatNextEmissionIsEqualTo(true)
      }
    }

  @Test
  fun `Doesn't need bootstrapping if the server can't be reached`() =
    runLoginTest(configure = { coEvery { fetchLoginMethods() } returns null }) {
      viewModel.serverStatus.test {
        assertThatNextEmissionIsEqualTo(Checking)
        assertThatNextEmissionIsEqualTo(Unreachable)
      }
      viewModel.needsBootstrap.test {
        assertThatNextEmissionIsEqualTo(false)
        expectNoEvents()
      }
    }

  @Test
  fun `Signing in with an API key`() = runLoginTest {
    coEvery { loginRequester.logIn(any<Token>()) } returns InvalidApiKey

    viewModel.loginFailure.test {
      assertThat(awaitItem()).isNull()

      viewModel.onSelectLoginMethod(ApiKey)
      viewModel.onEnterApiKey("  actual_abc123 ")
      viewModel.onClickSignIn()

      assertThat(awaitItem()).isEqualTo(InvalidApiKey)
      coVerify { loginRequester.logIn(Token("actual_abc123")) }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Signing in with an empty API key does nothing`() = runLoginTest {
    viewModel.onSelectLoginMethod(ApiKey)
    viewModel.onClickSignIn()
    coVerify(exactly = 0) { loginRequester.logIn(any<Token>()) }
  }

  @Test
  fun `Login token`() = runLoginTest {
    viewModel.token.test {
      expectNoEvents()

      preferences.token.set(Token(value = "abc123"))
      assertThatNextEmission().isNotNull()

      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private companion object {
    val OPENID_TOKEN = Token("openid-session")
    val OPENID_METHOD =
      AvailableLoginMethod(method = OpenId, displayName = "OpenID", isActive = true)
    const val REDIRECT_URL = "https://auth.example.com/authorize"
  }
}

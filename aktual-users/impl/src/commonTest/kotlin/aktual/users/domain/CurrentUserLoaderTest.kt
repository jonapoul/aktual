package aktual.users.domain

import aktual.api.client.AccountApi
import aktual.api.model.account.NeedsBootstrapResponse
import aktual.api.model.account.ValidateResponse
import aktual.core.model.PingStateHolder
import aktual.core.model.Token
import aktual.core.model.UserId
import aktual.core.model.UserRole
import aktual.di.LoggedInCoroutineScope
import aktual.test.TestCoroutineContexts
import aktual.test.assertThatNextEmissionIsEqualTo
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlin.test.Test
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

internal class CurrentUserLoaderTest {
  private val holder = CurrentUserHolder()
  private val pingState = PingStateHolder()
  private val accountApi = mockk<AccountApi>()

  private fun TestScope.loader(token: Token = SESSION_TOKEN) =
    CurrentUserLoader(
      scope = LoggedInCoroutineScope(backgroundScope),
      accountApi = accountApi,
      token = token,
      holder = holder,
      pingState = pingState,
      contexts = TestCoroutineContexts(UnconfinedTestDispatcher(testScheduler)),
    )

  @Test
  fun `Load once the server is reachable`() =
    runTest(UnconfinedTestDispatcher()) {
      givenServer(validate = validUser(), isMultiUser = true)
      loader().initialize()

      holder.test {
        assertThatNextEmissionIsEqualTo(null)

        pingState.update { Success }
        assertThatNextEmissionIsEqualTo(ADMIN.copy(isMultiUser = true))
      }
    }

  @Test
  fun `Retry when the server comes back`() =
    runTest(UnconfinedTestDispatcher()) {
      coEvery { accountApi.validate(SESSION_TOKEN) } throws IOException("offline")
      loader().initialize()

      holder.test {
        assertThatNextEmissionIsEqualTo(null)
        pingState.update { Success }
        expectNoEvents()

        givenServer(validate = validUser(), isMultiUser = false)
        pingState.update { Failure }
        pingState.update { Success }
        assertThatNextEmissionIsEqualTo(ADMIN)
      }
    }

  @Test
  fun `Missing permission is unknown role`() =
    runTest(UnconfinedTestDispatcher()) {
      givenServer(validate = validUser(permission = null), isMultiUser = false)
      loader().initialize()

      holder.test {
        assertThatNextEmissionIsEqualTo(null)
        pingState.update { Success }
        assertThatNextEmissionIsEqualTo(ADMIN.copy(role = Unknown))
      }
    }

  @Test
  fun `Password needs upgrade`() =
    runTest(UnconfinedTestDispatcher()) {
      givenServer(validate = validUser(passwordNeedsUpgrade = true), isMultiUser = false)
      loader().initialize()

      holder.test {
        assertThatNextEmissionIsEqualTo(null)
        pingState.update { Success }
        assertThatNextEmissionIsEqualTo(ADMIN.copy(passwordNeedsUpgrade = true))
      }
    }

  @Test
  fun `Nothing loaded for API keys`() =
    runTest(UnconfinedTestDispatcher()) {
      pingState.update { Success }
      loader(token = Token("actual_key")).initialize()

      holder.test { assertThatNextEmissionIsEqualTo(null) }
      coVerify(exactly = 0) { accountApi.validate(any()) }
    }

  @Test
  fun `Nothing loaded when validation fails`() =
    runTest(UnconfinedTestDispatcher()) {
      givenServer(
        validate = ValidateResponse.Failure(Unauthorized),
        isMultiUser = true,
      )
      pingState.update { Success }
      loader().initialize()

      holder.test { assertThatNextEmissionIsEqualTo(null) }
    }

  @Test
  fun `Clear on close`() =
    runTest(UnconfinedTestDispatcher()) {
      givenServer(validate = validUser(), isMultiUser = false)
      pingState.update { Success }
      val loader = loader()
      loader.initialize()

      holder.test {
        assertThatNextEmissionIsEqualTo(ADMIN)
        loader.close()
        assertThatNextEmissionIsEqualTo(null)
      }
    }

  @Test
  fun `Keep a newer login's user on close`() =
    runTest(UnconfinedTestDispatcher()) {
      givenServer(validate = validUser(), isMultiUser = false)
      pingState.update { Success }
      val old = loader()
      old.initialize()

      val newUser = ADMIN.copy(userId = UserId("other"))
      holder.update { newUser }
      old.close()

      holder.test { assertThatNextEmissionIsEqualTo(newUser) }
    }

  private fun givenServer(validate: ValidateResponse, isMultiUser: Boolean) {
    coEvery { accountApi.validate(SESSION_TOKEN) } returns validate
    coEvery { accountApi.needsBootstrap() } returns
      NeedsBootstrapResponse.Success(
        NeedsBootstrapResponse.Data(
          bootstrapped = true,
          loginMethod = OpenId,
          availableLoginMethods = emptyList(),
          isMultiUser = isMultiUser,
        ),
      )
  }

  private fun validUser(permission: UserRole? = Admin, passwordNeedsUpgrade: Boolean = false) =
    ValidateResponse.Success(
      ValidateResponse.Data(
        loginMethod = OpenId,
        userName = "alice",
        permission = permission,
        userId = UserId("user-1"),
        displayName = "Alice",
        passwordNeedsUpgrade = passwordNeedsUpgrade,
      ),
    )

  private companion object {
    val SESSION_TOKEN = Token("session")

    val ADMIN =
      CurrentUser(
        userId = UserId("user-1"),
        userName = "alice",
        displayName = "Alice",
        role = Admin,
        isMultiUser = false,
        loginMethod = OpenId,
      )
  }
}

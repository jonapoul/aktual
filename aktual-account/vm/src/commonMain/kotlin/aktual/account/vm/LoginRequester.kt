package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.model.account.FailureReason
import aktual.api.model.account.LoginRequest
import aktual.api.model.account.LoginResponse
import aktual.core.model.AvailableLoginMethod
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.OpenIdRedirects
import aktual.core.utils.isNetworkError
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.RunLevelController
import aktual.di.ServerChosenScope
import aktual.log
import aktual.prefs.AppPreferences
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

interface LoginRequester {
  // Session tokens the server sends back once an OpenID sign-in finishes
  val openIdTokens: Flow<Token>

  // Null if the server couldn't be reached
  suspend fun fetchLoginMethods(): List<AvailableLoginMethod>?

  suspend fun openIdFirstLogin(): OpenIdFirstLogin

  suspend fun logIn(
    password: Password,
    loginMethod: LoginMethod = LoginMethod.Password,
  ): LoginResult

  // An API key, or a session token from OpenID
  suspend fun logIn(token: Token): LoginResult

  // Opens the logged-in run level and stores the token, once the server has accepted it
  suspend fun onValidToken(token: Token): LoginResult
}

@ContributesBinding(ServerChosenScope::class)
class LoginRequesterImpl
internal constructor(
  private val accountApi: AccountApi,
  private val contexts: CoroutineContexts,
  private val preferences: AppPreferences,
  private val runLevelController: RunLevelController,
  private val openIdRedirects: OpenIdRedirects,
) : LoginRequester {
  override val openIdTokens: Flow<Token>
    get() = openIdRedirects.tokens

  override suspend fun fetchLoginMethods(): List<AvailableLoginMethod>? = runSuspendCatching {
    withContext(contexts.io) { accountApi.loginMethods().methods }
  }
    .onFailure { e -> log.w(e) { "Failed to fetch login methods" } }
    .getOrNull()

  override suspend fun openIdFirstLogin(): OpenIdFirstLogin = runSuspendCatching {
    withContext(contexts.io) { checkOpenIdFirstLogin() }
  }
    .onFailure { e -> log.w(e) { "Failed to check for a first OpenID login" } }
    .getOrDefault(CheckFailed)

  // Ported from upstream's packages/desktop-client/src/components/manager/subscribe/Login.tsx and
  // packages/loot-core/src/server/auth/app.ts (actualbudget/actual#9875). The login methods can't
  // say if the password is needed, since they leave it out when OpenID is enforced.
  private suspend fun checkOpenIdFirstLogin(): OpenIdFirstLogin {
    if (accountApi.ownerCreated()) return NotFirst
    val data = accountApi.needsBootstrap().data
    val needsPassword =
      data.firstOpenIdLoginNeedsPassword
        ?: data.availableLoginMethods.any { it.method == LoginMethod.Password }
    return if (needsPassword) FirstWithPassword else First
  }

  override suspend fun logIn(
    password: Password,
    loginMethod: LoginMethod,
  ): LoginResult {
    val response = runSuspendCatching {
      withContext(contexts.io) { login(password, loginMethod) }
    }
      .getOrElse { e ->
        return e.toLoginResult()
      }

    return when (response) {
      is Failure -> response.reason.toLoginResult()
      is Success -> response.data.toLoginResult()
    }
  }

  override suspend fun logIn(token: Token): LoginResult {
    val response = runSuspendCatching {
      withContext(contexts.io) { accountApi.validate(token) }
    }
      .getOrElse { e ->
        return e.toLoginResult()
      }

    return when (response) {
      is Failure ->
        if (response.reason == Unauthorized) {
          if (token.isApiKey) InvalidApiKey else TokenExpired
        } else {
          response.reason.toLoginResult()
        }

      is Success -> onValidToken(token)
    }
  }

  private suspend fun login(password: Password, loginMethod: LoginMethod): LoginResponse =
    when (loginMethod) {
      LoginMethod.Password -> accountApi.login(LoginRequest.Password(password))
      Header -> accountApi.login(LoginRequest.Header(), password)
      OpenId -> accountApi.login(LoginRequest.OpenId(password, openIdRedirects.returnUrl()))
      ApiKey,
      Unknown -> error("Unsupported login method $loginMethod")
    }

  private fun Throwable.toLoginResult(): LoginResult.Failure =
    if (isNetworkError()) {
      LoginResult.NetworkFailure(requireMessage())
    } else {
      LoginResult.OtherFailure(requireMessage())
    }

  override suspend fun onValidToken(token: Token): LoginResult {
    runLevelController.onLoggedIn(token)
    preferences.token.set(token)
    return LoginResult.Success(token)
  }

  // The OpenID ones are ported from upstream's
  // packages/desktop-client/src/components/manager/subscribe/Login.tsx (actualbudget/actual#10016)
  private fun FailureReason.toLoginResult(): LoginResult.Failure =
    when (this) {
      TokenExpired -> TokenExpired
      InvalidPassword -> InvalidPassword
      OpenIdEnforced -> OpenIdEnforced
      OpenIdNotConfigured -> OpenIdNotConfigured
      OpenIdProviderUnreachable -> OpenIdProviderUnreachable
      OpenIdSetupFailed -> OpenIdSetupFailed
      ConfigurationError -> InvalidConfiguration
      InvalidReturnUrl,
      InvalidRedirectUrl -> InvalidReturnUrl
      else -> LoginResult.OtherFailure(reason)
    }

  private suspend fun LoginResponse.Data.toLoginResult(): LoginResult =
    when (this) {
      is Invalid -> InvalidPassword

      is Redirect -> LoginResult.Redirect(returnUrl)

      is Valid -> onValidToken(token)
    }
}

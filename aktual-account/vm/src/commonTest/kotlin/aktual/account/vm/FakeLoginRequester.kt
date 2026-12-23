package aktual.account.vm

import aktual.core.model.AvailableLoginMethod
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.Token
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal class FakeLoginRequester : LoginRequester {
  var loginMethods: List<AvailableLoginMethod>? = emptyList()
  var firstLogin: OpenIdFirstLogin = NotFirst
  var onLogIn: suspend () -> LoginResult = { error("Unused") }

  val passwordLogins = mutableListOf<Pair<Password, LoginMethod>>()
  val tokenLogins = mutableListOf<Token>()

  override var openIdTokens: Flow<Token> = emptyFlow()

  override suspend fun fetchLoginMethods() = loginMethods

  override suspend fun openIdFirstLogin() = firstLogin

  override suspend fun logIn(password: Password, loginMethod: LoginMethod): LoginResult {
    passwordLogins += password to loginMethod
    return onLogIn()
  }

  override suspend fun logIn(token: Token): LoginResult {
    tokenLogins += token
    return onLogIn()
  }

  override suspend fun onValidToken(token: Token): LoginResult = error("Unused")
}

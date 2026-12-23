package aktual.test

import aktual.api.client.AccountApi
import aktual.api.model.account.BootstrapRequest
import aktual.api.model.account.BootstrapResponse
import aktual.api.model.account.ChangePasswordRequest
import aktual.api.model.account.ChangePasswordResponse
import aktual.api.model.account.LoginMethodsResponse
import aktual.api.model.account.LoginRequest
import aktual.api.model.account.LoginResponse
import aktual.api.model.account.NeedsBootstrapResponse
import aktual.api.model.account.ValidateResponse
import aktual.core.model.Password
import aktual.core.model.Token

// Set whichever responses the test needs. Throw from them to fail the request
class FakeAccountApi(
  var needsBootstrap: () -> NeedsBootstrapResponse.Success = { error("Unused") },
  var ownerCreated: () -> Boolean = { error("Unused") },
  var bootstrap: () -> BootstrapResponse.Success = { error("Unused") },
  var login: () -> LoginResponse = { error("Unused") },
  var validate: () -> ValidateResponse = { error("Unused") },
) : AccountApi {
  val validated = mutableListOf<Token>()

  override suspend fun needsBootstrap() = needsBootstrap.invoke()

  override suspend fun ownerCreated() = ownerCreated.invoke()

  override suspend fun bootstrap(body: BootstrapRequest) = bootstrap.invoke()

  override suspend fun login(body: LoginRequest.Password) = login.invoke()

  override suspend fun login(body: LoginRequest.OpenId) = login.invoke()

  override suspend fun login(body: LoginRequest.Header, password: Password) = login.invoke()

  override suspend fun validate(token: Token): ValidateResponse {
    validated += token
    return validate.invoke()
  }

  override suspend fun loginMethods(): LoginMethodsResponse.Success = error("Unused")

  override suspend fun changePassword(
    body: ChangePasswordRequest,
    token: Token,
  ): ChangePasswordResponse.Success = error("Unused")
}

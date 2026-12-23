package aktual.account.vm

import aktual.core.model.Token
import androidx.compose.runtime.Immutable

@Immutable
sealed interface LoginResult {
  data class Success(val token: Token) : LoginResult

  data class Redirect(val url: String) : LoginResult

  @Immutable sealed interface Failure : LoginResult

  data object InvalidPassword : Failure

  data object InvalidApiKey : Failure

  data object TokenExpired : Failure

  data object OpenIdEnforced : Failure

  data object OpenIdNotConfigured : Failure

  data object OpenIdProviderUnreachable : Failure

  // The server couldn't use its OpenID settings
  data object OpenIdSetupFailed : Failure

  data object InvalidConfiguration : Failure

  // The server doesn't allow redirecting back to this app after signing in
  data object InvalidReturnUrl : Failure

  data class HttpFailure(val code: Int, val message: String) : Failure

  data class NetworkFailure(val reason: String) : Failure

  data class OtherFailure(val reason: String) : Failure
}

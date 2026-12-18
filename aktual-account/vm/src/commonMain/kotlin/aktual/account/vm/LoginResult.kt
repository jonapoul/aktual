package aktual.account.vm

import aktual.core.model.Token
import androidx.compose.runtime.Immutable

@Immutable
sealed interface LoginResult {
  value class Success(val token: Token) : LoginResult

  value class Redirect(val url: String) : LoginResult

  @Immutable sealed interface Failure : LoginResult

  value object InvalidPassword : Failure

  value object InvalidApiKey : Failure

  value object TokenExpired : Failure

  value class HttpFailure(val code: Int, val message: String) : Failure

  value class NetworkFailure(val reason: String) : Failure

  value class OtherFailure(val reason: String) : Failure
}

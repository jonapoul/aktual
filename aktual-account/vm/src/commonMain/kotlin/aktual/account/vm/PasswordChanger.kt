package aktual.account.vm

import aktual.api.client.AccountApi
import aktual.api.model.account.ChangePasswordRequest
import aktual.api.model.account.ChangePasswordResponse
import aktual.core.model.Password
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.isNetworkError
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.LoggedInScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.withContext

fun interface PasswordChanger {
  suspend fun submit(password: Password, currentPassword: Password): ChangePasswordResult
}

@ContributesBinding(LoggedInScope::class)
class PasswordChangerImpl
internal constructor(
  private val token: Token,
  private val accountApi: AccountApi,
  private val contexts: CoroutineContexts,
) : PasswordChanger {
  override suspend fun submit(password: Password, currentPassword: Password): ChangePasswordResult =
    runSuspendCatching<ChangePasswordResult> { change(password, currentPassword) }
      .getOrElse { e -> e.toFailure() }

  private suspend fun change(
    password: Password,
    currentPassword: Password,
  ): ChangePasswordResult {
    val request = ChangePasswordRequest(password, currentPassword)
    return try {
      val response = withContext(contexts.io) { accountApi.changePassword(request, token) }
      log.v { "Received response: $response" }
      Success
    } catch (e: ResponseException) {
      log.e(TAG, e) { "HTTP failure changing password: status=${e.response.status}" }
      e.toResult()
    }
  }

  // Throws if the response isn't from Actual, like a proxy's error page
  private suspend fun ResponseException.toResult(): ChangePasswordResult {
    return when (val reason = response.body<ChangePasswordResponse.Failure>().reason) {
      InvalidCurrentPassword -> InvalidCurrentPassword
      InvalidPassword -> InvalidPassword
      TooManyRequests -> TooManyRequests
      else -> ChangePasswordResult.HttpFailure(response.status.value, reason.reason)
    }
  }

  private fun Throwable.toFailure(): ChangePasswordResult {
    log.e(TAG, this) { "Failed changing password" }
    return if (isNetworkError()) {
      NetworkFailure
    } else {
      ChangePasswordResult.OtherFailure(requireMessage())
    }
  }

  private companion object {
    const val TAG = "PasswordChanger"
  }
}

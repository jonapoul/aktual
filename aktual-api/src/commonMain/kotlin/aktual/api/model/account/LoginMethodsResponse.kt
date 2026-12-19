package aktual.api.model.account

import aktual.core.model.AvailableLoginMethod
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * https://github.com/actualbudget/actual/blob/master/packages/sync-server/src/app-account.js#L58-L61
 */
sealed interface LoginMethodsResponse {
  @Serializable
  value class Success(@SerialName("methods") val methods: List<AvailableLoginMethod>) :
    LoginMethodsResponse

  @Serializable
  value class Failure(@SerialName("reason") val reason: FailureReason) : LoginMethodsResponse
}

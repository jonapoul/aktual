package aktual.account.vm

internal sealed interface ChangePasswordResult {
  data object Success : ChangePasswordResult

  sealed interface Failure : ChangePasswordResult

  data object InvalidPassword : Failure

  data object InvalidCurrentPassword : Failure

  data object TooManyRequests : Failure

  data object NetworkFailure : Failure

  value class HttpFailure(val code: Int, val reason: String) : Failure

  value class OtherFailure(val reason: String) : Failure
}

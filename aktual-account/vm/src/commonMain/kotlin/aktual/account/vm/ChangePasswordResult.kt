package aktual.account.vm

internal sealed interface ChangePasswordResult {
  value object Success : ChangePasswordResult

  sealed interface Failure : ChangePasswordResult

  value object InvalidPassword : Failure

  value object InvalidCurrentPassword : Failure

  value object TooManyRequests : Failure

  value object NetworkFailure : Failure

  value class HttpFailure(val code: Int, val reason: String) : Failure

  value class OtherFailure(val reason: String) : Failure
}

package aktual.account.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ChangePasswordState {
  value object Loading : ChangePasswordState

  value object Success : ChangePasswordState

  sealed interface Failure : ChangePasswordState

  value object InvalidPassword : Failure

  value object InvalidCurrentPassword : Failure

  value object TooManyRequests : Failure

  // The password was changed, but logging back in with it failed
  value object SignInFailed : Failure

  value object PasswordsDontMatch : Failure

  value object NetworkFailure : Failure

  value object OtherFailure : Failure
}

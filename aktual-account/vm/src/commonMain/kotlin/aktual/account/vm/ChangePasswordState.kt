package aktual.account.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ChangePasswordState {
  data object Loading : ChangePasswordState

  data object Success : ChangePasswordState

  sealed interface Failure : ChangePasswordState

  data object InvalidPassword : Failure

  data object InvalidCurrentPassword : Failure

  data object TooManyRequests : Failure

  // The password was changed, but logging back in with it failed
  data object SignInFailed : Failure

  data object PasswordsDontMatch : Failure

  data object NetworkFailure : Failure

  data object OtherFailure : Failure
}

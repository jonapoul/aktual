package aktual.account.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface BootstrapState {
  value object Loading : BootstrapState

  sealed interface Failure : BootstrapState

  value object InvalidPassword : Failure

  value object PasswordsDontMatch : Failure

  // Someone else got there first, or an earlier attempt worked but its response was lost
  value object AlreadyBootstrapped : Failure

  value object TooManyRequests : Failure

  value object NetworkFailure : Failure

  value object OtherFailure : Failure
}

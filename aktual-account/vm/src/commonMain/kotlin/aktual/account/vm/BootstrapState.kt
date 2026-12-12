package aktual.account.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface BootstrapState {
  data object Loading : BootstrapState

  sealed interface Failure : BootstrapState

  data object InvalidPassword : Failure

  data object PasswordsDontMatch : Failure

  // Someone else got there first, or an earlier attempt worked but its response was lost
  data object AlreadyBootstrapped : Failure

  data object TooManyRequests : Failure

  data object NetworkFailure : Failure

  data object OtherFailure : Failure
}

package aktual.account.vm

import aktual.core.model.AktualVersions
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.utils.combineStates
import aktual.di.ServerChosenScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(ServerChosenScope::class)
class BootstrapViewModel
internal constructor(
  versionsStateHolder: AktualVersionsStateHolder,
  val serverUrl: ServerUrl,
  private val bootstrapper: ServerBootstrapper,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutablePassword1 = MutableStateFlow(Password.Empty)
  private val mutablePassword2 = MutableStateFlow(Password.Empty)
  private val mutableState = MutableStateFlow<BootstrapState?>(null)
  private val mutableLoggedIn = Channel<Unit>(capacity = Channel.CONFLATED)

  val versions: StateFlow<AktualVersions> = versionsStateHolder.asStateFlow()

  val inputPassword1: StateFlow<Password> = mutablePassword1.asStateFlow()
  val inputPassword2: StateFlow<Password> = mutablePassword2.asStateFlow()
  val state: StateFlow<BootstrapState?> = mutableState.asStateFlow()
  val loggedIn: Flow<Unit> = mutableLoggedIn.receiveAsFlow()

  val canSubmit: StateFlow<Boolean> =
    combineStates(mutablePassword1, mutablePassword2) { password1, password2 ->
      password1.isNotEmpty() && password2.isNotEmpty()
    }

  fun setPassword1(password: Password) = mutablePassword1.edit(password)

  fun setPassword2(password: Password) = mutablePassword2.edit(password)

  // The fields send their value again when they're recreated, which shouldn't clear the failure
  private fun MutableStateFlow<Password>.edit(password: Password) {
    if (value == password) return
    update { password }
    mutableState.update { state ->
      if (state is Failure && state !is AlreadyBootstrapped) null else state
    }
  }

  fun onLeaveConfirmPassword() {
    val password2 = mutablePassword2.value
    if (password2.isNotEmpty() && password2 != mutablePassword1.value) {
      mutableState.update { PasswordsDontMatch }
    }
  }

  fun submit() {
    if (mutableState.value is Loading) return

    val password = mutablePassword1.value
    if (mutablePassword2.value != password) {
      mutableState.update { PasswordsDontMatch }
      return
    }

    mutableState.update { Loading }
    viewModelScope.launch {
      val failure = bootstrapper.submit(password)
      if (failure == null) {
        // Keep loading until the screen closes
        mutableLoggedIn.send(Unit)
      } else {
        mutableState.update { failure }
      }
    }
  }
}

package aktual.account.vm

import aktual.core.model.AktualVersions
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.utils.combineStates
import aktual.di.LoggedInScope
import aktual.di.RunLevelController
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppPreferences
import aktual.prefs.delete
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(LoggedInScope::class)
class ChangePasswordViewModel
internal constructor(
  versionsStateHolder: AktualVersionsStateHolder,
  val serverUrl: ServerUrl,
  private val passwordChanger: PasswordChanger,
  private val loginRequester: LoginRequester,
  private val preferences: AppPreferences,
  private val runLevels: RunLevelController,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableCurrentPassword = MutableStateFlow(Password.Empty)
  private val mutablePassword1 = MutableStateFlow(Password.Empty)
  private val mutablePassword2 = MutableStateFlow(Password.Empty)
  private val mutableState = MutableStateFlow<ChangePasswordState?>(null)
  private val mutableToken = Channel<Token?>()
  private val mutableSignedOut = Channel<Unit>(capacity = Channel.CONFLATED)

  val versions: StateFlow<AktualVersions> = versionsStateHolder.asStateFlow()

  val currentPassword: StateFlow<Password> = mutableCurrentPassword.asStateFlow()
  val inputPassword1: StateFlow<Password> = mutablePassword1.asStateFlow()
  val inputPassword2: StateFlow<Password> = mutablePassword2.asStateFlow()
  val state: StateFlow<ChangePasswordState?> = mutableState.asStateFlow()
  val token: Flow<Token?> = mutableToken.receiveAsFlow()
  val signedOut: Flow<Unit> = mutableSignedOut.receiveAsFlow()

  val canSubmit: StateFlow<Boolean> =
    combineStates(
      mutableCurrentPassword,
      mutablePassword1,
      mutablePassword2,
      ::allEntered,
    )

  fun setCurrentPassword(password: Password) = mutableCurrentPassword.edit(password)

  fun setPassword1(password: Password) = mutablePassword1.edit(password)

  fun setPassword2(password: Password) = mutablePassword2.edit(password)

  // The fields send their value again when they're recreated, which shouldn't clear the failure
  private fun MutableStateFlow<Password>.edit(password: Password) {
    if (value == password) return
    update { password }
    mutableState.update { state -> if (state is Failure && state !is SignInFailed) null else state }
  }

  fun onLeaveConfirmPassword() {
    val password2 = mutablePassword2.value
    if (password2.isNotEmpty() && password2 != mutablePassword1.value) {
      mutableState.update { PasswordsDontMatch }
    }
  }

  fun submit() {
    val password = mutablePassword1.value
    val password2 = mutablePassword2.value
    if (password2 != password) {
      mutableState.update { PasswordsDontMatch }
      return
    }

    val currentPassword = mutableCurrentPassword.value
    mutableState.update { Loading }
    viewModelScope.launch {
      val changePasswordResult = passwordChanger.submit(password, currentPassword)
      log.d(TAG) { "result = $changePasswordResult" }
      val newState: ChangePasswordState =
        when (changePasswordResult) {
          Success -> Success
          InvalidPassword -> InvalidPassword
          InvalidCurrentPassword -> InvalidCurrentPassword
          TooManyRequests -> TooManyRequests
          NetworkFailure -> NetworkFailure
          is HttpFailure -> OtherFailure
          is OtherFailure -> OtherFailure
        }
      mutableState.update { newState }

      if (changePasswordResult is Success) {
        log.d(TAG) { "Logging in..." }
        val loginResult = loginRequester.logIn(password)
        handleLoginResult(loginResult)
      }
    }
  }

  // The old token stopped working when the password changed, so drop it before going to login
  fun signOut() {
    viewModelScope.launch {
      preferences.token.delete()
      runLevels.onLoggedOut()
      mutableSignedOut.send(Unit)
    }
  }

  private suspend fun handleLoginResult(loginResult: LoginResult) {
    log.d { "loginResult = $loginResult" }
    if (loginResult is Success) {
      // Give the user time to see the success message
      delay(SUCCESS_DELAY)
      mutableToken.send(loginResult.token)
    } else {
      mutableState.update { SignInFailed }
    }
  }

  private fun allEntered(current: Password, p1: Password, p2: Password) =
    current.isNotEmpty() && p1.isNotEmpty() && p2.isNotEmpty()

  private companion object {
    const val TAG = "ChangePasswordViewModel"

    val SUCCESS_DELAY = 1.seconds
  }
}

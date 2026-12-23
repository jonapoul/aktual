package aktual.account.vm

import aktual.core.model.AktualVersions
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.BuildConfig
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.utils.ResettableStateFlow
import aktual.core.utils.combineStates
import aktual.di.ServerChosenScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppPreferences
import aktual.prefs.asStateFlow
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(ServerChosenScope::class)
class LoginViewModel(
  private val loginRequester: LoginRequester,
  versionsStateHolder: AktualVersionsStateHolder,
  preferences: AppPreferences,
  buildConfig: BuildConfig,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableEnteredPassword = ResettableStateFlow(buildConfig.defaultPassword)
  private val mutableEnteredApiKey = ResettableStateFlow(Token(""))
  private val mutableIsLoading = ResettableStateFlow(false)
  private val mutableLoginFailure = ResettableStateFlow<LoginResult.Failure?>(null)
  private val mutableLoginMethods = MutableStateFlow<ImmutableList<LoginMethod>>(persistentListOf())
  private val mutableSelectedLoginMethod = MutableStateFlow(LoginMethod.Password)
  private val mutableOpenIdFirstLogin = MutableStateFlow(OpenIdFirstLogin.Checking)
  private val mutableServerStatus = MutableStateFlow(ServerStatus.Checking)
  private val mutableNeedsBootstrap = MutableStateFlow(false)
  private val mutableOpenIdRedirectUrl = ResettableStateFlow<String?>(null)

  private val mutableEvents =
    MutableSharedFlow<LoginEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )

  private var loginJob: Job? = null
  private var methodsJob: Job? = null
  private var timeoutJob: Job? = null
  private var hasPickedMethod = false

  val events: SharedFlow<LoginEvent> = mutableEvents.asSharedFlow()
  val enteredPassword: StateFlow<Password> = mutableEnteredPassword.asStateFlow()
  val enteredApiKey: StateFlow<Token> = mutableEnteredApiKey.asStateFlow()
  val versions: StateFlow<AktualVersions> = versionsStateHolder.asStateFlow()
  val isLoading: StateFlow<Boolean> = mutableIsLoading.asStateFlow()
  val loginMethods: StateFlow<ImmutableList<LoginMethod>> = mutableLoginMethods.asStateFlow()
  val selectedLoginMethod: StateFlow<LoginMethod> = mutableSelectedLoginMethod.asStateFlow()
  val openIdFirstLogin: StateFlow<OpenIdFirstLogin> = mutableOpenIdFirstLogin.asStateFlow()
  val serverUrl: StateFlow<ServerUrl?> = preferences.serverUrl.asStateFlow(viewModelScope)
  val serverStatus: StateFlow<ServerStatus> = mutableServerStatus.asStateFlow()

  // The server has no password yet, or was reset, so there's nothing to log in with
  val needsBootstrap: StateFlow<Boolean> = mutableNeedsBootstrap.asStateFlow()

  // Set while waiting for the user to finish an OpenID sign-in in the browser
  val openIdRedirectUrl: StateFlow<String?> = mutableOpenIdRedirectUrl.asStateFlow()

  val loginFailure: StateFlow<LoginResult.Failure?> =
    combineStates(mutableLoginFailure, isLoading) { failure, loading ->
      if (loading) null else failure
    }

  val token: Flow<Token> = preferences.token.asFlow().filterNotNull()

  init {
    fetchLoginMethods()

    viewModelScope.launch {
      loginRequester.openIdTokens.collect { token ->
        mutableOpenIdRedirectUrl.reset()
        mutableIsLoading.update { true }
        val result = loginRequester.logIn(token)
        mutableIsLoading.update { false }
        if (result is Failure) mutableLoginFailure.update { result }
      }
    }
  }

  fun retryConnection() {
    if (methodsJob?.isActive == true) return
    fetchLoginMethods()
  }

  fun retryOpenIdCheck() {
    if (methodsJob?.isActive == true) return
    methodsJob = viewModelScope.launch { checkOpenIdFirstLogin() }
  }

  private suspend fun checkOpenIdFirstLogin() {
    mutableOpenIdFirstLogin.update { Checking }
    val firstLogin = loginRequester.openIdFirstLogin()
    mutableOpenIdFirstLogin.update { firstLogin }
  }

  private fun fetchLoginMethods() {
    mutableServerStatus.update { Checking }
    methodsJob = viewModelScope.launch {
      val fetched = loginRequester.fetchLoginMethods()
      mutableServerStatus.update { if (fetched == null) Unreachable else Connected }
      mutableNeedsBootstrap.update { fetched != null && fetched.isEmpty() }
      val availableLoginMethods = fetched.orEmpty().filter { it.method != Unknown }
      // Servers don't list API keys as a login method, so always offer it
      val serverMethods =
        availableLoginMethods.map { it.method }.ifEmpty { listOf(LoginMethod.Password) }
      val loginMethods = (serverMethods + LoginMethod.ApiKey).distinct().toImmutableList()
      mutableLoginMethods.update { loginMethods }
      val firstActive = availableLoginMethods.firstOrNull { it.isActive }
      val keepPicked = hasPickedMethod && mutableSelectedLoginMethod.value in loginMethods
      if (firstActive != null && !keepPicked) {
        mutableSelectedLoginMethod.update { firstActive.method }
      }
      if (OpenId in loginMethods) checkOpenIdFirstLogin()
    }
  }

  fun clearState() {
    mutableEnteredPassword.reset()
    mutableEnteredApiKey.reset()
    mutableIsLoading.reset()
    mutableLoginFailure.reset()
    mutableOpenIdRedirectUrl.reset()
  }

  fun onCancelOpenId() {
    mutableOpenIdRedirectUrl.reset()
  }

  fun onEnterPassword(password: String) {
    mutableEnteredPassword.update { Password(password) }
  }

  fun onEnterApiKey(apiKey: String) {
    mutableEnteredApiKey.update { Token(apiKey.trim()) }
  }

  fun onSelectLoginMethod(method: LoginMethod) {
    hasPickedMethod = true
    mutableSelectedLoginMethod.update { method }
    mutableLoginFailure.reset()
    mutableOpenIdRedirectUrl.reset()
  }

  fun onClickSignIn(loginMethod: LoginMethod = mutableSelectedLoginMethod.value) {
    log.v { "onClickSignIn with method=$loginMethod" }
    val password = mutableEnteredPassword.value
    val apiKey = mutableEnteredApiKey.value
    if (loginMethod == LoginMethod.Password && password == Empty) return
    if (loginMethod == ApiKey && apiKey.value.isEmpty()) return
    if (loginMethod == OpenId && !canSignInWithOpenId(password)) return
    mutableIsLoading.update { true }
    mutableLoginFailure.reset()

    cancelJobs()
    loginJob = viewModelScope.launch {
      val result =
        if (loginMethod == ApiKey) {
          loginRequester.logIn(apiKey)
        } else {
          loginRequester.logIn(password, loginMethod)
        }

      timeoutJob?.cancel()
      timeoutJob = null

      log.d(TAG) { "Login result = $result" }
      mutableIsLoading.update { false }

      when (result) {
        is Failure -> mutableLoginFailure.update { result }
        is Redirect -> {
          mutableOpenIdRedirectUrl.update { result.url }
          mutableEvents.tryEmit(LoginEvent.Redirect(result.url))
        }

        is Success -> Unit // handled via token flow
      }
    }
    timeoutJob = viewModelScope.launch {
      delay(5.seconds)
      log.w(TAG) { "Login timed out" }
      mutableIsLoading.update { false }
      mutableEvents.tryEmit(Timeout)
      cancelJobs()
    }
  }

  private fun canSignInWithOpenId(password: Password): Boolean =
    when (mutableOpenIdFirstLogin.value) {
      Checking,
      CheckFailed -> false
      FirstWithPassword -> password != Empty
      NotFirst,
      First -> true
    }

  private fun cancelJobs() {
    loginJob?.cancel()
    loginJob = null
    timeoutJob?.cancel()
    timeoutJob = null
  }

  private companion object {
    const val TAG = "LoginViewModel"
  }
}

package aktual.apilog.vm

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallRepository
import aktual.apilog.ApiMessage
import aktual.apilog.RecordedApiCall
import aktual.budget.proto.SyncBodyDecoder
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.TimeZoneProvider
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppLockAuthenticator
import aktual.prefs.SecurityPreferences
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.toLocalDateTime

@Stable
@AssistedInject
class ApiCallViewModel
internal constructor(
  @Assisted private val id: ApiCallId,
  private val repository: ApiCallRepository,
  private val timeZones: TimeZoneProvider,
  private val contexts: CoroutineContexts,
  private val syncDecoder: SyncBodyDecoder,
  private val security: SecurityPreferences,
  private val authenticator: AppLockAuthenticator,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableState = MutableStateFlow<ApiCallState>(Loading)
  val state: StateFlow<ApiCallState> = mutableState.asStateFlow()

  // Kept to rebuild the details with sync values shown, which are never stored that way
  private var loaded: Pair<RecordedApiCall, DecodedSync>? = null

  init {
    viewModelScope.launch {
      val state =
        runSuspendCatching(::load).getOrElse { e ->
          log.e(TAG, e) { "Failed loading API call $id" }
          Missing
        }
      mutableState.update { state }
    }
  }

  // Pretty-printing large bodies is slow, so keep it off the main thread
  private suspend fun load(): ApiCallState =
    withContext(contexts.default) {
      val call = repository.call(id) ?: return@withContext Missing
      val sync = syncDecoder.decode(call.call)
      loaded = call to sync
      ApiCallState.Loaded(call.toDetails(sync, reveal = false), canReveal = !sync.isEmpty)
    }

  // Shows the hidden sync values on this screen only, after the app lock prompt if that's on
  fun reveal() {
    val [call, sync] = loaded ?: return
    viewModelScope.launch {
      if (!unlocked()) return@launch
      val details = withContext(contexts.default) { call.toDetails(sync, reveal = true) }
      mutableState.update { ApiCallState.Loaded(details, canReveal = true, revealed = true) }
    }
  }

  private suspend fun unlocked(): Boolean =
    !security.appLockEnabled.get() || !authenticator.isAvailable() || authenticator.authenticate()

  private fun RecordedApiCall.toDetails(sync: DecodedSync, reveal: Boolean): ApiCallDetails {
    val request = message(call.request, sync.request?.toText(reveal), reveal)
    val response = call.response?.let { message(it, sync.response?.toText(reveal), reveal) }
    // Exports always hide sync values
    val exported =
      if (reveal) {
        message(call.request, sync.request?.toText(), reveal = false) to
          call.response?.let { message(it, sync.response?.toText(), reveal = false) }
      } else {
        request to response
      }
    return ApiCallDetails(
      id = id,
      client = call.client,
      method = call.method,
      url = call.url,
      endpoint = call.endpoint,
      time = call.startedAt.toLocalDateTime(timeZones.get()),
      duration = call.duration,
      outcome = call.outcome,
      statusCode = call.statusCode,
      error = call.error,
      request = request,
      response = response,
      text = ApiCallFormatter.text(call, exported.first, exported.second),
      curl = ApiCallFormatter.curl(call),
    )
  }

  private fun message(message: ApiMessage, decoded: String?, reveal: Boolean) =
    ApiCallFormatter.message(message, decoded, copyable = !reveal)

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(@Assisted id: ApiCallId): ApiCallViewModel
  }

  private companion object {
    const val TAG = "ApiCallViewModel"
  }
}

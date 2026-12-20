package aktual.apilog.vm

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallRepository
import aktual.apilog.RecordedApiCall
import aktual.core.utils.TimeZoneProvider
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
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
import kotlinx.datetime.toLocalDateTime

@Stable
@AssistedInject
class ApiCallViewModel
internal constructor(
  @Assisted private val id: ApiCallId,
  private val repository: ApiCallRepository,
  private val timeZones: TimeZoneProvider,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableState = MutableStateFlow<ApiCallState>(Loading)
  val state: StateFlow<ApiCallState> = mutableState.asStateFlow()

  init {
    viewModelScope.launch {
      val call = repository.call(id)
      mutableState.update { if (call == null) Missing else ApiCallState.Loaded(call.toDetails()) }
    }
  }

  private fun RecordedApiCall.toDetails(): ApiCallDetails {
    val request = ApiCallFormatter.message(call.request)
    val response = call.response?.let(ApiCallFormatter::message)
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
      text = ApiCallFormatter.text(call, request, response),
      curl = ApiCallFormatter.curl(call),
    )
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(@Assisted id: ApiCallId): ApiCallViewModel
  }
}

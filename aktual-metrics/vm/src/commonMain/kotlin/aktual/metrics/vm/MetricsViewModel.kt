package aktual.metrics.vm

import aktual.api.client.MetricsApi
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.isNetworkError
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.LoggedInScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.metrics.vm.MetricsState.Failure
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

@Stable
@ViewModelKey
@ContributesIntoMap(LoggedInScope::class)
class MetricsViewModel
internal constructor(
  private val metricsApi: MetricsApi,
  private val contexts: CoroutineContexts,
  private val clock: Clock,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val fetchCount = MutableStateFlow(value = 0)
  private val mutableState = MutableStateFlow<MetricsState>(Loading)

  val state: StateFlow<MetricsState> = mutableState.asStateFlow()

  init {
    viewModelScope.launch { fetchCount.collectLatest { counter -> fetchMetrics(counter) } }
  }

  fun refresh() {
    fetchCount.update { it + 1 }
  }

  private suspend fun fetchMetrics(counter: Int) {
    log.d { "fetchMetrics counter=$counter" }
    mutableState.update { Loading }
    runSuspendCatching(::loadMetrics).onFailure(::onFetchFailed)
  }

  private suspend fun loadMetrics() {
    val response = withContext(contexts.io) { metricsApi.getMetrics() }
    log.v { "fetchMetrics success: $response" }
    val state = MetricsState.Success(response.memory, response.uptime, lastUpdate = clock.now())
    mutableState.update { state }
  }

  private fun onFetchFailed(e: Throwable) {
    when (e) {
      is SerializationException -> {
        log.e(e) { "Failed deserializing metrics response" }
        mutableState.update { Failure(e.requireMessage()) }
      }
      else if e.isNetworkError() -> {
        log.e(e) { "Failed I/O when fetching metrics" }
        mutableState.update { Disconnected }
      }
      else -> {
        log.e(e) { "Failed fetching metrics" }
        mutableState.update { Failure(e.requireMessage()) }
      }
    }
  }
}

package aktual.apilog.vm

import aktual.apilog.ApiCallFilter
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiCallRepository
import aktual.apilog.ApiCallSummary
import aktual.apilog.ApiClient
import aktual.core.model.BuildConfig
import aktual.core.utils.AppDirectory
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.TimeZoneProvider
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import java.io.OutputStream
import kotlin.uuid.Uuid
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.toLocalDateTime
import okio.FileSystem
import okio.Path
import okio.buffer

@Stable
@AssistedInject
class ApiCallsViewModel
internal constructor(
  @Assisted initialFilters: ApiCallFilters,
  private val repository: ApiCallRepository,
  preferences: AppPreferences,
  private val timeZones: TimeZoneProvider,
  private val contexts: CoroutineContexts,
  private val buildConfig: BuildConfig,
  private val directory: AppDirectory,
  private val fileSystem: FileSystem,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val filters = MutableStateFlow(initialFilters)
  private val mutableQuery = MutableStateFlow(initialFilters.query)

  // Separate from the filters so the search field updates without waiting for the database
  val query: StateFlow<String> = mutableQuery.asStateFlow()

  // Pairs each list with the filters that made it, so the two never disagree in the state
  private val filteredCalls =
    combine(filters, mutableQuery) { f, q -> f.copy(query = q) }
      .flatMapLatest { f -> repository.observeCalls(f.toFilter()).map { f to it } }

  val state: StateFlow<ApiCallsState> =
    viewModelScope.launchMolecule(Immediate) {
      val allCalls by remember { repository.observeCalls() }.collectAsState(initial = null)
      val calls by remember { filteredCalls }.collectAsState(initial = null)
      val isRecording by remember {
        preferences.recordApiCalls.asFlow()
      }
        .collectAsState(initial = null)

      val all = allCalls
      val filtered = calls
      val recording = isRecording
      if (all == null || filtered == null || recording == null) {
        ApiCallsState.Loading
      } else {
        ApiCallsState.Loaded(
          calls = filtered.second.map { it.toItem() }.toImmutableList(),
          totalCount = all.size,
          isRecording = recording,
          filters = filtered.first,
        )
      }
    }

  fun search(query: String) = mutableQuery.update { query }

  fun toggle(client: ApiClient) = filters.update {
    it.copy(clients = it.clients.toggled(client).toImmutableSet())
  }

  fun toggle(outcome: ApiCallOutcome) = filters.update {
    it.copy(outcomes = it.outcomes.toggled(outcome).toImmutableSet())
  }

  // Every stored call as a HAR file, whatever the filters. Null when it couldn't be written
  suspend fun exportHar(): HarExport? =
    withContext(contexts.io) {
      // A name of its own, so a second export can't overwrite or delete this one's file
      runSuspendCatching { writeHar(directory / "api-calls-${Uuid.random()}.har") }
        .onFailure { e -> log.e(TAG, e) { "Failed exporting API calls" } }
        .getOrNull()
    }

  // Written to a file a page at a time, so a full log with its bodies never sits in memory
  private suspend fun writeHar(path: Path): HarExport {
    var written = false
    // A real finally, so a cancelled or failed export doesn't leave a partial file behind
    try {
      fileSystem.sink(path).buffer().use { sink ->
        ApiCallHar.write(sink, buildConfig.versionName) { after ->
          repository.callsAfter(after, HAR_PAGE_SIZE)
        }
      }
      written = true
    } finally {
      if (!written) fileSystem.delete(path, mustExist = false)
    }
    return HarExport(
      fileName = HAR_FILE,
      write = { output ->
        fileSystem.source(path).buffer().inputStream().use { it.copyTo(output) }
      },
      onDone = { fileSystem.delete(path, mustExist = false) },
    )
  }

  fun deleteAll() {
    viewModelScope.launch {
      log.i(TAG) { "Deleting all API calls" }
      repository.clear()
    }
  }

  private fun <T> Set<T>.toggled(value: T): Set<T> =
    if (value in this) this - value else this + value

  private fun ApiCallFilters.toFilter() = ApiCallFilter(clients, outcomes, query)

  private fun ApiCallSummary.toItem() =
    ApiCallItem(
      id = id,
      client = client,
      method = method,
      endpoint = endpoint,
      time = startedAt.toLocalDateTime(timeZones.get()),
      duration = duration,
      outcome = outcome,
      statusCode = statusCode,
    )

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(@Assisted initialFilters: ApiCallFilters): ApiCallsViewModel
  }

  private companion object {
    const val TAG = "ApiCallsViewModel"
    const val HAR_FILE = "aktual-api-calls.har"
    const val HAR_PAGE_SIZE = 50
  }
}

/** [write] copies the file into a destination the platform picked. [onDone] deletes it. */
@Immutable
data class HarExport(
  val fileName: String,
  val write: (OutputStream) -> Unit,
  val onDone: () -> Unit,
)

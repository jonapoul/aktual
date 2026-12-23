package aktual.about.vm

import aktual.about.data.GithubRepository
import aktual.core.model.AktualVersions
import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.BuildConfig
import aktual.core.utils.TimeZoneProvider
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.savedstate.SavedState
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.format
import kotlinx.datetime.offsetIn
import kotlinx.datetime.toLocalDateTime

@Stable
@AssistedInject
class AboutViewModel
internal constructor(
  @Assisted private val savedState: SavedStateHandle,
  private val buildConfig: BuildConfig,
  private val githubRepository: GithubRepository,
  private val timeZones: TimeZoneProvider,
  aktualVersionsStateHolder: AktualVersionsStateHolder,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  @AssistedFactory
  @ViewModelAssistedFactoryKey(AboutViewModel::class)
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ViewModelAssistedFactory {
    override fun create(extras: CreationExtras): AboutViewModel =
      create(extras.createSavedStateHandle())

    fun create(@Assisted savedState: SavedStateHandle): AboutViewModel
  }

  val buildState: StateFlow<BuildState> =
    viewModelScope.launchMolecule(Immediate) {
      val versions by aktualVersionsStateHolder.collectAsState()
      buildState(versions)
    }

  private val mutableCheckUpdatesState = MutableStateFlow(restoreCheckUpdatesState())
  val checkUpdatesState: StateFlow<CheckUpdatesState> = mutableCheckUpdatesState.asStateFlow()

  private var checkUpdatesJob: Job? = null

  val reportIssueUrl: String = "${buildConfig.repoUrl}/issues/new"

  init {
    savedState.setSavedStateProvider(KEY_CHECK_UPDATES) {
      encodeToSavedState(mutableCheckUpdatesState.value)
    }
  }

  private fun restoreCheckUpdatesState(): CheckUpdatesState {
    val restored =
      savedState.get<SavedState>(KEY_CHECK_UPDATES)?.let {
        decodeFromSavedState<CheckUpdatesState>(it)
      }

    return when (restored) {
      null,
      is Checking -> Inactive

      Inactive,
      NoUpdateFound,
      is Failed,
      is UpdateFound -> restored
    }
  }

  fun fetchLatestRelease() {
    log.d { "fetchLatestRelease" }
    checkUpdatesJob?.cancel()
    mutableCheckUpdatesState.update { Checking }

    checkUpdatesJob = viewModelScope.launch {
      val state = githubRepository.fetchLatestRelease()
      log.d(TAG) { "fetchLatestRelease -> $state" }
      mutableCheckUpdatesState.update {
        when (state) {
          NoNewUpdate -> NoUpdateFound
          NoReleases -> NoUpdateFound
          PrivateRepo -> CheckUpdatesState.Failed(cause = "Repo inaccessible")
          is Failure -> CheckUpdatesState.Failed(state.errorMessage)
          is UpdateAvailable ->
            CheckUpdatesState.UpdateFound(
              version = state.release.versionName,
              url = state.release.htmlUrl,
            )
        }
      }
    }
  }

  fun cancelUpdateCheck() {
    log.d { "cancelUpdateCheck" }
    checkUpdatesJob?.cancel()
    checkUpdatesJob = null
    mutableCheckUpdatesState.update { Inactive }
  }

  private fun buildState(versions: AktualVersions): BuildState {
    val zone = timeZones.get()
    val buildTime = buildConfig.buildTime
    return BuildState(
      versions = versions,
      buildDate = buildTime.format(BuildDateFormat, buildTime.offsetIn(zone)),
      buildType = buildConfig.buildType.takeUnless { buildConfig.isRelease },
      year = buildTime.toLocalDateTime(zone).year,
      appSourceUrl = buildConfig.repoUrl,
      serverSourceUrl = "https://github.com/actualbudget/actual",
    )
  }

  private companion object {
    const val TAG = "AboutViewModel"
    const val KEY_CHECK_UPDATES = "check_updates_state"
  }
}

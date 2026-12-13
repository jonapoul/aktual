package aktual.about.vm

import aktual.about.data.LicensesRepository
import aktual.about.model.LicensesLoadState
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class LicensesViewModel
internal constructor(
  private val licensesRepository: LicensesRepository,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableState = MutableStateFlow<LicensesState>(Loading)
  private val mutableSorting = MutableStateFlow<LicenseSorting>(ByArtifact)
  private val mutableQuery = MutableStateFlow("")

  val sorting: StateFlow<LicenseSorting> = mutableSorting.asStateFlow()
  val query: StateFlow<String> = mutableQuery.asStateFlow()

  val licensesState: StateFlow<LicensesState> =
    viewModelScope.launchMolecule(Immediate) {
      val licensesState by mutableState.collectAsState()
      val sorting by mutableSorting.collectAsState()
      val query by mutableQuery.collectAsState()

      when (val licenses = licensesState) {
        is Loaded -> licenses.sortedBy(sorting).filteredBy(query)
        Loading,
        NoneFound,
        is Failure -> licenses
      }
    }

  init {
    load()
  }

  fun load() {
    log.d { "load" }
    mutableState.update { Loading }
    viewModelScope.launch {
      val licensesState =
        when (val loadState = licensesRepository.loadLicenses()) {
          is Failure -> LicensesState.Failure(loadState.cause)
          is Success -> loadState.toLicensesState()
        }

      mutableState.update { licensesState }
    }
  }

  private fun LicensesLoadState.Success.toLicensesState() =
    if (libraries.isEmpty()) {
      LicensesState.NoneFound
    } else {
      LicensesState.Loaded(libraries.toImmutableList())
    }

  fun setSorting(sorting: LicenseSorting) {
    log.d { "setSorting $sorting" }
    mutableSorting.update { sorting }
  }

  fun setQuery(query: String) {
    mutableQuery.update { query }
  }
}

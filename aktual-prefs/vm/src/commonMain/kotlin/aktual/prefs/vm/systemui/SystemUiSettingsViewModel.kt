package aktual.prefs.vm.systemui

import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.prefs.SystemUiPreferences
import aktual.prefs.vm.BooleanPreference
import aktual.prefs.vm.ListPreference
import aktual.prefs.vm.collectAsState
import aktual.prefs.vm.launchAndSet
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.StateFlow

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SystemUiSettingsViewModel
internal constructor(
  preferences: SystemUiPreferences,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  val state: StateFlow<SystemUiSettingsState> =
    viewModelScope.launchMolecule(Immediate) {
      val showBottomBar by collectAsState(preferences.showBottomBar)
      val startTab by collectAsState(preferences.startTab)
      val rowActions by collectAsState(preferences.rowActions)
      SystemUiSettingsState(
        showStatusBar =
          BooleanPreference(
            value = showBottomBar,
            onChange = { launchAndSet(preferences.showBottomBar, it) },
          ),
        startTab =
          ListPreference(
            value = startTab,
            onChange = { launchAndSet(preferences.startTab, it) },
          ),
        rowActions =
          ListPreference(
            value = rowActions,
            onChange = { launchAndSet(preferences.rowActions, it) },
          ),
      )
    }
}

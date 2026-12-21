package aktual.prefs.vm.diagnostics

import aktual.prefs.vm.BooleanPreference
import androidx.compose.runtime.Immutable

@Immutable
data class DiagnosticsSettingsState(
  val recordApiCalls: BooleanPreference,
  val recordSyncData: BooleanPreference,
)

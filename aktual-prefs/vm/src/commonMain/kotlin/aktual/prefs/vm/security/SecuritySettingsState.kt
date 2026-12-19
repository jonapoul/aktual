package aktual.prefs.vm.security

import aktual.prefs.AppLockTimeout
import aktual.prefs.vm.BooleanPreference
import aktual.prefs.vm.ListPreference
import androidx.compose.runtime.Immutable

@Immutable
value class SecuritySettingsState(
  val appLockEnabled: BooleanPreference,
  val appLockTimeout: ListPreference<AppLockTimeout>,
  val hidePreviewInAppSwitcher: BooleanPreference,
  val autoSavePayeeLocations: BooleanPreference,
  val lookUpPayeeAddresses: BooleanPreference,
  val isLocationSupported: Boolean,
  val hasLocationPermission: Boolean,
  val isScreenLockAvailable: Boolean,
)

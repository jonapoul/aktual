package aktual.test

import aktual.prefs.AppLockTimeout
import aktual.prefs.SecurityPreferences

class FakeSecurityPreferences(autoSavePayeeLocations: Boolean = true) : SecurityPreferences {
  override val appLockEnabled = InMemoryPreference(default = false)
  override val appLockTimeout = InMemoryPreference(AppLockTimeout.Default)
  override val hidePreviewInAppSwitcher = InMemoryPreference(default = true)
  override val autoSavePayeeLocations = InMemoryPreference(autoSavePayeeLocations)
  override val lookUpPayeeAddresses = InMemoryPreference(default = false)
}

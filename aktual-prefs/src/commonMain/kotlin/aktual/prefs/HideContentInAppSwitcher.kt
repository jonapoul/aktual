package aktual.prefs

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Forced on by the app lock, since the app switcher's picture is taken before the app can lock. */
fun SecurityPreferences.hideContentInAppSwitcher(): Flow<Boolean> =
  combine(hidePreviewInAppSwitcher.asFlow(), appLockEnabled.asFlow()) { hidePreview, lockEnabled ->
    hidePreview || lockEnabled
  }

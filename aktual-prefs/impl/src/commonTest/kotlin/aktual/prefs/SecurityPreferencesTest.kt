package aktual.prefs

import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import app.cash.turbine.test
import kotlin.test.Test
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.test.runTest

class SecurityPreferencesTest {
  @Test
  fun `App lock enabled`() = runTest {
    val preferences = SecurityPreferencesImpl(buildPreferences(unconfinedDispatcher))
    with(preferences.appLockEnabled) {
      asFlow().test {
        assertThatNextEmissionIsEqualTo(false)
        set(true)
        assertThatNextEmissionIsEqualTo(true)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun `App lock timeout`() = runTest {
    val preferences = SecurityPreferencesImpl(buildPreferences(unconfinedDispatcher))
    with(preferences.appLockTimeout) {
      asFlow().test {
        assertThatNextEmissionIsEqualTo(Minutes1)
        set(Minutes5)
        assertThatNextEmissionIsEqualTo(Minutes5)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun `App lock always hides content in the app switcher`() = runTest {
    val preferences = SecurityPreferencesImpl(buildPreferences(unconfinedDispatcher))
    preferences.hidePreviewInAppSwitcher.set(false)
    preferences.hideContentInAppSwitcher().distinctUntilChanged().test {
      assertThatNextEmissionIsEqualTo(false)
      preferences.appLockEnabled.set(true)
      assertThatNextEmissionIsEqualTo(true)
      preferences.appLockEnabled.set(false)
      assertThatNextEmissionIsEqualTo(false)
      preferences.hidePreviewInAppSwitcher.set(true)
      assertThatNextEmissionIsEqualTo(true)
      cancelAndIgnoreRemainingEvents()
    }
  }
}

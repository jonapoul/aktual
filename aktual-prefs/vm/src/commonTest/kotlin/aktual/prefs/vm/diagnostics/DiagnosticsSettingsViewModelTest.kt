package aktual.prefs.vm.diagnostics

import aktual.prefs.AppPreferencesImpl
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class DiagnosticsSettingsViewModelTest {
  @Test
  fun `Recording API calls is off by default and can be turned on`() = runTest {
    val preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val viewModel = DiagnosticsSettingsViewModel(preferences, viewModelContext = viewModelContext)

    viewModel.state.test {
      val initial = awaitItem()
      assertThat(initial.recordApiCalls.value).isFalse()

      initial.recordApiCalls.onChange(true)
      assertThat(awaitItem().recordApiCalls.value).isTrue()
      assertThat(preferences.recordApiCalls.get()).isTrue()

      cancelAndIgnoreRemainingEvents()
    }
  }
}

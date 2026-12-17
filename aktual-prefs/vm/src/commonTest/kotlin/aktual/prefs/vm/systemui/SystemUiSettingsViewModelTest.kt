package aktual.prefs.vm.systemui

import aktual.core.model.RowActions
import aktual.prefs.SystemUiPreferencesImpl
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class SystemUiSettingsViewModelTest {
  @Test
  fun `Bottom bar preference changes`() = runTest {
    val preferences = SystemUiPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val viewModel = SystemUiSettingsViewModel(preferences, viewModelContext = viewModelContext)

    viewModel.state.test {
      assertThat(awaitItem().showStatusBar.value).isTrue()

      preferences.showBottomBar.set(false)
      assertThat(awaitItem().showStatusBar.value).isFalse()

      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Start tab preference changes`() = runTest {
    val preferences = SystemUiPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val viewModel = SystemUiSettingsViewModel(preferences, viewModelContext = viewModelContext)

    viewModel.state.test {
      val initial = awaitItem().startTab
      assertThat(initial.value).isEqualTo(Home)

      initial.onChange(Reports)
      assertThat(awaitItem().startTab.value).isEqualTo(Reports)
      assertThat(preferences.startTab.get()).isEqualTo(Reports)

      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Row actions preference changes`() = runTest {
    val preferences = SystemUiPreferencesImpl(buildPreferences(unconfinedDispatcher))
    val viewModel = SystemUiSettingsViewModel(preferences, viewModelContext = viewModelContext)

    viewModel.state.test {
      val initial = awaitItem().rowActions
      val other = if (initial.value == Swipe) RowActions.Menu else RowActions.Swipe

      initial.onChange(other)
      assertThat(awaitItem().rowActions.value).isEqualTo(other)
      assertThat(preferences.rowActions.get()).isEqualTo(other)

      cancelAndIgnoreRemainingEvents()
    }
  }
}

package aktual.prefs.vm.theme

import aktual.api.client.ThemeApi
import aktual.core.model.ThemeId
import aktual.prefs.ThemePreferencesImpl
import aktual.prefs.vm.inspect.FakeCustomThemeCache
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import aktual.theme.CustomColors
import aktual.theme.CustomThemeRepo
import aktual.theme.CustomThemeSummary
import aktual.theme.LightColors
import aktual.theme.MidnightColors
import aktual.theme.toCustomColors
import app.cash.turbine.test
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class ThemeSettingsViewModelTest {
  private val cache = FakeCustomThemeCache()

  @Test
  fun `Custom theme preview has no swatch until it loads`() = runTest {
    cache.save(Custom)
    val viewModel = buildViewModel(nightTheme = Custom.id)

    viewModel.previews().test {
      val light = ThemePreview(LightColors.id, Day, LightColors.swatch())
      assertThatNextEmissionIsEqualTo(
        persistentListOf(light, ThemePreview(Custom.id, Night, swatch = null)),
      )
      assertThatNextEmissionIsEqualTo(
        persistentListOf(light, ThemePreview(Custom.id, Night, Custom.swatch())),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Theme that isn't on the device has no swatch until it's saved`() = runTest {
    val viewModel = buildViewModel(nightTheme = Custom.id)

    viewModel.previews().test {
      val light = ThemePreview(LightColors.id, Day, LightColors.swatch())
      assertThatNextEmissionIsEqualTo(
        persistentListOf(light, ThemePreview(Custom.id, Night, swatch = null)),
      )
      advanceUntilIdle()
      expectNoEvents()

      cache.save(Custom)
      assertThatNextEmissionIsEqualTo(
        persistentListOf(light, ThemePreview(Custom.id, Night, Custom.swatch())),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  private suspend fun TestScope.buildViewModel(nightTheme: ThemeId): ThemeSettingsViewModel {
    val preferences = ThemePreferencesImpl(buildPreferences(unconfinedDispatcher))
    preferences.nightTheme.set(nightTheme)
    return ThemeSettingsViewModel(preferences, EmptyThemeApi, cache, viewModelContext)
  }

  private fun ThemeSettingsViewModel.previews() = state.map { it.previews }.distinctUntilChanged()

  private object EmptyThemeApi : ThemeApi {
    override suspend fun fetchCatalog(): List<CustomThemeSummary> = emptyList()

    override suspend fun fetchTheme(summary: CustomThemeSummary): CustomColors =
      error("No theme for ${summary.repo}")
  }

  private companion object {
    val Custom = MidnightColors.toCustomColors("Custom", CustomThemeRepo("user", "custom"))
  }
}

package aktual.prefs.vm.search

import aktual.budget.model.SyncedPrefKey.FeatureFlag
import aktual.core.l10n.StringLookup
import aktual.core.model.Coordinates
import aktual.core.utils.LocationProvider
import aktual.prefs.vm.FakeNightlyUpdates
import aktual.prefs.vm.search.SearchSettingsState.Results
import aktual.prefs.vm.security.ShouldShowSecuritySettings
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource

class SearchSettingsViewModelTest {
  @Test
  fun `Blank query prompts for input`() = runTest {
    val viewModel = buildViewModel()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(NoQuery)
      viewModel.setQuery("   ")
      advanceUntilIdle()
      expectNoEvents()
    }
  }

  @Test
  fun `Query matching nothing gives no results`() = runTest {
    val viewModel = buildViewModel()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(NoQuery)
      viewModel.setQuery("definitely not a setting")
      assertThatNextEmissionIsEqualTo(NoResults)
    }
  }

  @Test
  fun `Matches a group and the preferences in it, with their paths`() = runTest {
    val viewModel = buildViewModel()

    viewModel.setQuery("system")

    viewModel.state.test {
      assertThat(awaitResults())
        .containsExactly(
          SettingsSearchResult(
            title = "theme system group",
            kind = Group,
            page = Theme,
            path = persistentListOf("theme"),
          ),
          SettingsSearchResult(
            title = "theme use system",
            kind = Preference,
            page = Theme,
            path = persistentListOf("theme", "theme system group"),
          ),
        )
    }
  }

  @Test
  fun `Pages come before groups and preferences`() = runTest {
    val viewModel = buildViewModel()

    viewModel.setQuery("format")

    viewModel.state.test {
      val results = awaitResults()
      assertThat(results.first())
        .isEqualTo(
          SettingsSearchResult(
            title = "format group",
            kind = Page,
            page = Format,
            path = persistentListOf(),
          ),
        )
      assertThat(results.map { it.kind }.distinct())
        .containsExactly(
          SettingsSearchKind.Page,
          SettingsSearchKind.Group,
          SettingsSearchKind.Preference,
        )
    }
  }

  @Test
  fun `Same preference in two groups gives two results`() = runTest {
    val viewModel = buildViewModel()

    viewModel.setQuery("blur radius")

    viewModel.state.test {
      assertThat(awaitResults().map { it.path.last() })
        .containsExactly("ui bars title", "ui dialogs title")
    }
  }

  @Test
  fun `Location settings hidden when unsupported`() = runTest {
    val viewModel = buildViewModel(locationSupported = false)

    viewModel.setQuery("security")

    viewModel.state.test {
      val results = if (ShouldShowSecuritySettings) awaitResults() else emptyList()
      assertThat(results.filter { "location" in it.title }).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Security settings only shown where supported`() = runTest {
    val viewModel = buildViewModel()

    viewModel.setQuery("app lock")

    viewModel.state.test {
      if (ShouldShowSecuritySettings) {
        assertThat(awaitResults().map { it.page }).containsExactly(SettingsPage.Security)
      } else {
        advanceUntilIdle()
        assertThat(expectMostRecentItem()).isEqualTo(NoResults)
      }
    }
  }

  @Test
  fun `Update settings only shown where supported`() = runTest {
    val viewModel = buildViewModel(updatesSupported = true)

    viewModel.setQuery("nightly")

    viewModel.state.test {
      assertThat(awaitResults().map { it.page }).containsExactly(SettingsPage.Updates)
    }
  }

  @Test
  fun `Update settings hidden when unsupported`() = runTest {
    val viewModel = buildViewModel(updatesSupported = false)

    viewModel.setQuery("nightly")

    viewModel.state.test {
      advanceUntilIdle()
      assertThat(expectMostRecentItem()).isEqualTo(NoResults)
    }
  }

  @Test
  fun `Budget settings disabled with no budget open`() = runTest {
    val viewModel = buildViewModel(budgetName = null)

    viewModel.setQuery("first day")

    viewModel.state.test {
      val results = awaitResults()
      assertThat(results).extracting(SettingsSearchResult::page).containsExactly(SettingsPage.Dates)
      assertThat(results.single().isEnabled).isFalse()
    }
  }

  @Test
  fun `Currency settings only shown while currency support is on`() = runTest {
    val hidden = buildViewModel(budgetName = "My Budget")
    hidden.setQuery("symbol position")
    hidden.state.test {
      advanceUntilIdle()
      assertThat(expectMostRecentItem()).isEqualTo(NoResults)
    }

    val shown = buildViewModel(budgetName = "My Budget", flags = setOf(CurrencySupport))
    shown.setQuery("symbol position")
    shown.state.test {
      assertThat(awaitResults().map { it.title }).containsExactly("currency symbol position")
    }
  }

  @Test
  fun `Budget automations UI flag only shown while goal templates are on`() = runTest {
    val hidden = buildViewModel(budgetName = "My Budget")
    hidden.setQuery("goal templates ui")
    hidden.state.test {
      advanceUntilIdle()
      assertThat(expectMostRecentItem()).isEqualTo(NoResults)
    }

    val shown = buildViewModel(budgetName = "My Budget", flags = setOf(GoalTemplates))
    shown.setQuery("goal templates ui")
    shown.state.test {
      assertThat(awaitResults().map { it.title }).containsExactly("experimental goal templates ui")
    }
  }

  @Test
  fun `Finds experimental features in the open budget`() = runTest {
    val viewModel = buildViewModel(budgetName = "My Budget")

    viewModel.setQuery("forecast")

    viewModel.state.test {
      assertThat(awaitResults())
        .containsExactly(
          SettingsSearchResult(
            title = "experimental balance forecast report",
            kind = Preference,
            page = Experimental,
            path = persistentListOf("experimental", "experimental synced"),
            budgetName = "My Budget",
          ),
        )
    }
  }

  @Test
  fun `Finds advanced tools in the open budget`() = runTest {
    val viewModel = buildViewModel(budgetName = "My Budget")

    viewModel.setQuery("repair")

    viewModel.state.test {
      val results = awaitResults()
      assertThat(results)
        .containsExactly(
          SettingsSearchResult(
            title = "advanced repair",
            kind = Preference,
            page = Advanced,
            path = persistentListOf("advanced", "advanced troubleshooting"),
            budgetName = "My Budget",
          ),
        )
      assertThat(results.single().isEnabled).isTrue()
    }
  }

  @Test
  fun `Advanced settings disabled with no budget open`() = runTest {
    val viewModel = buildViewModel(budgetName = null)

    viewModel.setQuery("budget id")

    viewModel.state.test {
      val results = awaitResults()
      assertThat(results)
        .extracting(SettingsSearchResult::page)
        .containsExactly(SettingsPage.Advanced)
      assertThat(results.single().isEnabled).isFalse()
    }
  }

  @Test
  fun `Budget settings carry the open budget's name`() = runTest {
    val viewModel = buildViewModel(budgetName = "My Budget")

    viewModel.setQuery("first day")

    viewModel.state.test {
      val results = awaitResults()
      assertThat(results)
        .containsExactly(
          SettingsSearchResult(
            title = "format first day",
            kind = Preference,
            page = Dates,
            path = persistentListOf("common dates"),
            budgetName = "My Budget",
          ),
        )
      assertThat(results.single().isEnabled).isTrue()
    }
  }

  private suspend fun ReceiveTurbine<SearchSettingsState>.awaitResults():
    List<
      SettingsSearchResult,
    > {
    var state = awaitItem()
    while (state !is Results) state = awaitItem()
    cancelAndIgnoreRemainingEvents()
    return state.settings
  }

  private fun TestScope.buildViewModel(
    locationSupported: Boolean = true,
    budgetName: String? = null,
    updatesSupported: Boolean = false,
    flags: Set<FeatureFlag> = emptySet(),
  ) =
    SearchSettingsViewModel(
      savedState = SavedStateHandle(),
      strings = FakeStringLookup,
      locationProvider = FakeLocationProvider(locationSupported),
      nightlyUpdates = FakeNightlyUpdates(updatesSupported),
      openBudgetName = { flowOf(budgetName) },
      openBudgetFlags = { flowOf(flags) },
      viewModelContext = viewModelContext,
    )

  // "settings_ui_blur_radius" -> "ui blur radius"
  private object FakeStringLookup : StringLookup {
    override suspend fun get(resource: StringResource): String =
      resource.key.removePrefix("settings_").replace('_', ' ')
  }

  private class FakeLocationProvider(override val isSupported: Boolean) : LocationProvider {
    override fun hasPermission() = true

    override suspend fun currentLocation(): Coordinates? = null
  }
}

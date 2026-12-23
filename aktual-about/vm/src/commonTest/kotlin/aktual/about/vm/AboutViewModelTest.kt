package aktual.about.vm

import aktual.about.data.LatestReleaseState
import aktual.about.data.LatestReleaseState.UpdateAvailable
import aktual.about.vm.CheckUpdatesState.UpdateFound
import aktual.core.model.AktualVersionsStateHolder
import aktual.test.TestBuildConfig
import aktual.test.TestInstant
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import github.api.model.GithubRelease
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class AboutViewModelTest {
  // real
  private lateinit var viewModel: AboutViewModel
  private lateinit var aktualVersionsStateHolder: AktualVersionsStateHolder

  // fake
  private var latestRelease: LatestReleaseState = NoNewUpdate

  private fun runAboutTest(action: suspend TestScope.() -> Unit) = runTest {
    aktualVersionsStateHolder = AktualVersionsStateHolder(TestBuildConfig)

    viewModel =
      AboutViewModel(
        savedState = SavedStateHandle(),
        buildConfig = TestBuildConfig,
        githubRepository = { latestRelease },
        timeZones = Default,
        aktualVersionsStateHolder = aktualVersionsStateHolder,
        viewModelContext = viewModelContext,
      )
    action()
  }

  @Test
  fun `Successfully fetch new release`() = runAboutTest {
    // Given the repo returns a new update
    val url = "www.website.com/whatever"
    val version = "2.3.4"
    val model =
      GithubRelease(
        versionName = version,
        publishedAt = TestInstant,
        htmlUrl = url,
        tagName = "v1.2.3",
      )
    latestRelease = UpdateAvailable(model)

    viewModel.checkUpdatesState.test {
      assertThatNextEmissionIsEqualTo(Inactive)

      // When we fetch updates
      viewModel.fetchLatestRelease()
      assertThatNextEmissionIsEqualTo(Checking)

      // Then an update is returned
      assertThatNextEmissionIsEqualTo(UpdateFound(version, url))

      // When we cancel the dialog
      viewModel.cancelUpdateCheck()

      // Then the dialog is dismissed
      assertThatNextEmissionIsEqualTo(Inactive)
      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }
}

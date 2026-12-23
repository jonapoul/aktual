package aktual.about.vm

import aktual.about.model.Apache2
import aktual.about.model.ArtifactDetail
import aktual.about.model.ArtifactScm
import aktual.about.model.LicensesLoadState
import aktual.about.model.LicensesLoadState.Failure
import aktual.about.model.LicensesLoadState.Success
import aktual.about.vm.LicensesState.Loaded
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.unconfinedViewModelContext
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import kotlin.test.Test
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class LicensesViewModelTest {
  // real
  private lateinit var viewModel: LicensesViewModel

  // fake
  private var loadState: LicensesLoadState = Success(emptyList())

  @Test
  fun `Reload data after failure`() = runTest {
    // Given the repository data access fails
    val message = "something broke"
    loadState = Failure(message)

    // When
    buildViewModel()

    viewModel.licensesState.test {
      // Then an error state is returned
      assertThatNextEmissionIsEqualTo(LicensesState.Failure(message))

      // Given the repo now fetches successfully
      loadState = Success(listOf(EXAMPLE_MODEL))

      // When
      viewModel.load()

      // Then a success state is returned
      assertThatNextEmissionIsEqualTo(Loading)
      assertLoaded(EXAMPLE_MODEL)
      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Handle empty licenses list`() = runTest {
    // Given the repo now fetches successfully, but nothing is in the list
    loadState = Success(emptyList())

    // When
    buildViewModel()

    viewModel.licensesState.test {
      // Then
      assertThatNextEmissionIsEqualTo(NoneFound)
      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Sort licenses`() = runTest {
    // Given libraries in their default order
    val apple = EXAMPLE_MODEL.copy(artifactId = "a", name = "apple", spdxLicenses = setOf(MIT))
    val zebra = EXAMPLE_MODEL.copy(artifactId = "b", name = "Zebra")
    val unnamed = EXAMPLE_MODEL.copy(artifactId = "mango", name = null, spdxLicenses = emptySet())
    val models = listOf(apple, zebra, unnamed)
    loadState = Success(models)

    buildViewModel()

    viewModel.licensesState.test {
      assertLoaded(models)

      viewModel.setSorting(ByName)
      assertLoaded(apple, unnamed, zebra)

      // Artifacts without a license go last
      viewModel.setSorting(ByLicense)
      assertLoaded(zebra, apple, unnamed)

      viewModel.setSorting(ByArtifact)
      assertLoaded(models)

      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun TestScope.buildViewModel() {
    viewModel =
      LicensesViewModel(
        licensesRepository = { loadState },
        viewModelContext = unconfinedViewModelContext,
      )
  }

  private suspend fun TurbineTestContext<LicensesState>.assertLoaded(
    vararg models: ArtifactDetail,
  ) {
    assertLoaded(models.toList())
  }

  private suspend fun TurbineTestContext<LicensesState>.assertLoaded(models: List<ArtifactDetail>) {
    assertThatNextEmissionIsEqualTo(Loaded(models.toImmutableList()))
  }

  private companion object {
    val MIT = Apache2.copy(identifier = "MIT", name = "MIT License")

    val EXAMPLE_MODEL =
      ArtifactDetail(
        groupId = "com.website",
        artifactId = "something",
        name = "Something",
        spdxLicenses = setOf(Apache2),
        scm = ArtifactScm("www.website.com"),
        version = "1.2.3",
      )
  }
}

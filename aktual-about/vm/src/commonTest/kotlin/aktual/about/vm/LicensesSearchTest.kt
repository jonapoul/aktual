package aktual.about.vm

import aktual.about.data.LicensesRepository
import aktual.about.model.Apache2
import aktual.about.model.ArtifactDetail
import aktual.about.model.LicensesLoadState.Success
import aktual.about.vm.LicensesState.Loaded
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.unconfinedViewModelContext
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.mockk
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class LicensesSearchTest {
  private val repository = mockk<LicensesRepository>()

  private fun TestScope.buildViewModel(
    artifacts: List<ArtifactDetail> = ALL,
  ): LicensesViewModel {
    coEvery { repository.loadLicenses() } returns Success(artifacts)
    return LicensesViewModel(repository, viewModelContext = unconfinedViewModelContext)
  }

  @Test
  fun `Blank query shows everything`() = runTest {
    val viewModel = buildViewModel()

    viewModel.licensesState.test {
      assertThatNextEmissionIsEqualTo(Loaded(ALL.toImmutableList()))
      viewModel.setQuery("   ")
      advanceUntilIdle()
      expectNoEvents()
    }
  }

  @Test
  fun `Query matching nothing gives an empty list`() = runTest {
    val viewModel = buildViewModel()

    viewModel.licensesState.test {
      assertThatNextEmissionIsEqualTo(Loaded(ALL.toImmutableList()))
      viewModel.setQuery("definitely not a library")
      assertThatNextEmissionIsEqualTo(
        Loaded(persistentListOf(), query = "definitely not a library"),
      )
    }
  }

  @Test
  fun `Matches names case-insensitively`() = runTest {
    val viewModel = buildViewModel()

    viewModel.licensesState.test {
      assertThatNextEmissionIsEqualTo(Loaded(ALL.toImmutableList()))
      viewModel.setQuery(" MANGO ")
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(MANGO), query = "MANGO"))
    }
  }

  @Test
  fun `Matches artifact, version and license`() = runTest {
    val viewModel = buildViewModel()

    viewModel.licensesState.test {
      assertThatNextEmissionIsEqualTo(Loaded(ALL.toImmutableList()))

      viewModel.setQuery("com.fruit:kiwi")
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(KIWI), query = "com.fruit:kiwi"))

      viewModel.setQuery("7.8.9")
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(PLUM), query = "7.8.9"))

      viewModel.setQuery("mit license")
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(KIWI), query = "mit license"))
    }
  }

  @Test
  fun `Name matches come first`() = runTest {
    val byGroup = MANGO.copy(groupId = "com.plum", artifactId = "other", name = "Other")
    val viewModel = buildViewModel(listOf(byGroup, PLUM))

    viewModel.licensesState.test {
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(byGroup, PLUM)))
      viewModel.setQuery("plum")
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(PLUM, byGroup), query = "plum"))
    }
  }

  private companion object {
    val MANGO =
      ArtifactDetail(
        groupId = "com.fruit",
        artifactId = "mango",
        name = "Mango",
        spdxLicenses = setOf(Apache2),
        version = "1.2.3",
      )

    val KIWI =
      MANGO.copy(
        artifactId = "kiwi",
        name = null,
        spdxLicenses = setOf(Apache2.copy(identifier = "MIT", name = "MIT License")),
      )

    val PLUM = MANGO.copy(artifactId = "plum", name = "Plum", version = "7.8.9")

    val ALL = listOf(MANGO, KIWI, PLUM)
  }
}

package aktual.about.data

import aktual.about.model.Apache2
import aktual.about.model.ArtifactDetail
import aktual.about.model.ArtifactScm
import aktual.about.model.LicensesLoadState
import aktual.about.model.UnknownLicense
import aktual.core.utils.Assets
import aktual.test.TestCoroutineContexts
import aktual.test.getResourceAsStream
import aktual.test.standardDispatcher
import assertk.assertThat
import assertk.assertions.isDataClassEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.source

class LicensesRepositoryTest {
  private lateinit var licensesRepository: LicensesRepository
  private lateinit var assets: Assets

  @Test
  fun `Parse valid JSON`() = runTest {
    // Given
    buildRepo(assetResource = "valid.json")

    // When
    val state = licensesRepository.loadLicenses()

    // Then
    val moleculeRuntime =
      ArtifactDetail(
        groupId = "app.cash.molecule",
        artifactId = "molecule-runtime",
        version = "2.1.0",
        name = "Molecule Runtime",
        spdxLicenses = setOf(Apache2),
        scm = ArtifactScm(url = "https://github.com/cashapp/molecule"),
      )

    val composeMaterialRipple =
      ArtifactDetail(
        groupId = "androidx.compose.material",
        artifactId = "material-ripple",
        version = "1.7.8",
        name = "Compose Material Ripple",
        spdxLicenses = setOf(Apache2),
        scm = ArtifactScm(url = "https://cs.android.com/androidx/platform/frameworks/support"),
      )

    val fragmentKtx =
      ArtifactDetail(
        groupId = "androidx.fragment",
        artifactId = "fragment-ktx",
        version = "1.8.6",
        name = "Fragment Kotlin Extensions",
        spdxLicenses = setOf(Apache2),
        scm = ArtifactScm(url = "https://cs.android.com/androidx/platform/frameworks/support"),
      )

    val slf4jApi =
      ArtifactDetail(
        groupId = "org.slf4j",
        artifactId = "slf4j-api",
        version = "2.0.17",
        name = "SLF4J API Module",
        unknownLicenses =
          setOf(UnknownLicense(name = "MIT", url = "https://opensource.org/license/mit")),
        scm = ArtifactScm(url = "https://github.com/qos-ch/slf4j/slf4j-parent"),
      )

    assertThat(state)
      .isDataClassEqualTo(
        LicensesLoadState.Success(
          libraries =
            listOf(
              ActualBudget,
              composeMaterialRipple,
              fragmentKtx,
              moleculeRuntime,
              RedactedScriptFont,
              MaterialDesignIcons,
              ObtainiumBadge,
              slf4jApi,
              InterFont,
              Flagpack,
            ),
        ),
      )
  }

  private fun TestScope.buildRepo(assetResource: String) {
    assets = Assets { getResourceAsStream(assetResource).source() }
    licensesRepository =
      LicensesRepositoryImpl(assets = assets, contexts = TestCoroutineContexts(standardDispatcher))
  }
}

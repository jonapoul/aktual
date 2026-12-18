package aktual.about.vm

import aktual.about.model.ArtifactDetail
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Immutable
sealed interface LicensesState {
  value object Loading : LicensesState

  /** [query] is the trimmed search the [artifacts] were filtered by, empty when not searching */
  data class Loaded(val artifacts: ImmutableList<ArtifactDetail>, val query: String = "") :
    LicensesState

  value object NoneFound : LicensesState

  value class Failure(val errorMessage: String) : LicensesState
}

enum class LicenseSorting {
  ByArtifact,
  ByName,
  ByLicense,
}

internal fun LicensesState.Loaded.sortedBy(sorting: LicenseSorting) =
  when (sorting) {
    // LicensesRepository already sorts by artifact
    ByArtifact -> this
    ByName ->
      copy(artifacts = artifacts.sortedBy { it.displayName().lowercase() }.toImmutableList())
    ByLicense ->
      copy(
        artifacts =
          artifacts
            .sortedWith(compareBy(nullsLast()) { it.licenseName()?.lowercase() })
            .toImmutableList(),
      )
  }

internal fun LicensesState.Loaded.filteredBy(query: String): LicensesState.Loaded {
  val trimmed = query.trim()
  if (trimmed.isEmpty()) return this

  // Artifacts matching by name come before those only matching on other fields
  val matching =
    artifacts
      .filter { it.matches(trimmed) }
      .sortedBy { !it.displayName().contains(trimmed, ignoreCase = true) }

  return copy(artifacts = matching.toImmutableList(), query = trimmed)
}

private fun ArtifactDetail.matches(query: String): Boolean =
  displayName().contains(query, ignoreCase = true) ||
    "$groupId:$artifactId".contains(query, ignoreCase = true) ||
    version.contains(query, ignoreCase = true) ||
    licenseName()?.contains(query, ignoreCase = true) == true

internal fun ArtifactDetail.displayName(): String = name ?: artifactId

internal fun ArtifactDetail.licenseName(): String? =
  spdxLicenses.firstOrNull()?.name ?: unknownLicenses.firstOrNull()?.name

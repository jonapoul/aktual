package aktual.about.data

import github.api.model.GithubRelease

sealed interface LatestReleaseState {
  // Releases found, but nothing newer than the one installed
  value object NoNewUpdate : LatestReleaseState

  // No releases have been created on GitHub
  value object NoReleases : LatestReleaseState

  // Couldn't access the repo - it's probably set to private
  value object PrivateRepo : LatestReleaseState

  value class UpdateAvailable(val release: GithubRelease) : LatestReleaseState

  value class Failure(val errorMessage: String) : LatestReleaseState
}

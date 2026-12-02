package aktual.about.data

import aktual.about.data.LatestReleaseState.UpdateAvailable
import aktual.core.model.BuildConfig
import aktual.core.utils.runCatchingCancellable
import alakazam.kotlin.CoroutineContexts
import dev.zacsweers.metro.Inject
import github.api.GithubApi
import github.api.model.GithubRelease
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.JsonConvertException
import java.io.IOException
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

@Inject
class GithubRepository
internal constructor(
  private val contexts: CoroutineContexts,
  private val githubApi: GithubApi,
  private val buildConfig: BuildConfig,
) {
  suspend fun fetchLatestRelease(): LatestReleaseState =
    runCatchingCancellable(
      attempt = { fetch() },
      onFailure = { it.toFailure() },
    )

  private suspend fun fetch(): LatestReleaseState {
    val releases =
      withContext(contexts.io) {
        githubApi.getReleases(user = "jonapoul", repo = "aktual", perPage = PAGE_SIZE)
      }

    // Pre-releases are only offered to debug builds. The rolling nightly pre-release has its own
    // check, since it's always newer than the build that was released
    val latest =
      releases
        .filter {
          !it.isDraft && it.tagName != NIGHTLY_TAG && (buildConfig.isDebug || !it.isPrerelease)
        }
        .maxByOrNull { it.publishedAt ?: DISTANT_PAST }
    val publishedAt = latest?.publishedAt
    return when {
      latest == null || publishedAt == null -> NoReleases

      buildConfig.baseVersionName == latest.clippedVersion() -> NoNewUpdate

      else ->
        if (publishedAt > buildConfig.buildTime) {
          UpdateAvailable(latest)
        } else {
          NoNewUpdate
        }
    }
  }

  private fun Throwable.toFailure(): LatestReleaseState {
    val errorMessage =
      when (this) {
        is ResponseException ->
          if (response.status == NotFound) {
            return PrivateRepo
          } else {
            with(response.status) { "HTTP error $value: $description" }
          }

        is SerializationException,
        is JsonConvertException -> "Failed decoding JSON: $message"

        is IOException -> "IO failure: $message"

        else -> "Other error - ${javaClass.simpleName}: $message"
      }
    return LatestReleaseState.Failure(errorMessage)
  }

  private fun GithubRelease.clippedVersion(): String =
    versionName.replace(ANY_LETTER, replacement = "")

  companion {
    private val ANY_LETTER = "[a-zA-z]".toRegex()

    // Releases come newest first, with pre-releases and drafts among them
    private const val PAGE_SIZE = 20
    private const val NIGHTLY_TAG = "nightly"
  }
}

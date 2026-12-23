package aktual.about.data

import aktual.about.model.ArtifactDetail
import aktual.about.model.LicensesLoadState
import aktual.core.utils.Assets
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import okio.buffer
import okio.use

fun interface LicensesRepository {
  suspend fun loadLicenses(): LicensesLoadState
}

@ContributesBinding(AppScope::class)
class LicensesRepositoryImpl
internal constructor(private val assets: Assets, private val contexts: CoroutineContexts) :
  LicensesRepository {
  override suspend fun loadLicenses(): LicensesLoadState =
    runSuspendCatching(::load).getOrElse { e -> LicensesLoadState.Failure(e.requireMessage()) }

  private suspend fun load(): LicensesLoadState {
    val jsonString =
      withContext(contexts.io) {
        assets.open(LICENSES_FILENAME).buffer().use { it.readUtf8() }
      }

    val dirtyLibraries =
      withContext(contexts.default) {
        LicensesJson.decodeFromString(
          deserializer = ListSerializer(ArtifactDetail.serializer()),
          string = jsonString,
        )
      }

    val sorted = (dirtyLibraries + NonLibraryArtifacts).sortedBy { it.id }
    return LicensesLoadState.Success(sorted)
  }

  private companion object {
    const val LICENSES_FILENAME = "licensee.json"
  }
}

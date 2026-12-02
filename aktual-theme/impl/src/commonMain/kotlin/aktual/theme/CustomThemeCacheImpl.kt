package aktual.theme

import aktual.core.utils.AppDirectory
import aktual.di.AppScope
import aktual.log
import alakazam.kotlin.CoroutineContexts
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class CustomThemeCacheImpl
internal constructor(
  appDirectory: AppDirectory,
  private val fileSystem: FileSystem,
  private val contexts: CoroutineContexts,
) : CustomThemeCache {
  private val themesDir = appDirectory.get() / "themes"
  private val summariesFile = themesDir / "summaries.json"

  // Kept outside themesDir so clearing the cache doesn't wipe them
  private val localThemesDir = appDirectory.get() / "local-themes"
  private val localThemesVersion = MutableStateFlow(0)
  private val downloadedThemesVersion = MutableStateFlow(0)

  init {
    fileSystem.createDirectory(themesDir)
    fileSystem.createDirectory(localThemesDir)
  }

  private val Path.isDirectory
    get() = fileSystem.metadataOrNull(this)?.isDirectory == true

  private val Path.isRegularFile
    get() = fileSystem.metadataOrNull(this)?.isRegularFile == true

  override suspend fun repos(): List<CustomThemeRepo> =
    withContext(contexts.io) {
      fileSystem
        .listOrEmpty(themesDir)
        .filter { it.isDirectory }
        .flatMap { userDir ->
          fileSystem
            .list(userDir)
            .filter { it.isRegularFile }
            .map { repoFile ->
              CustomThemeRepo(
                userName = userDir.name,
                repoName = repoFile.name.removeSuffix(JSON_SUFFIX),
              )
            }
        }
    }

  override suspend fun summaries(): List<CustomThemeSummary> {
    val exists = withContext(contexts.io) { fileSystem.exists(summariesFile) }
    if (!exists) {
      return emptyList()
    }

    return try {
      val json = read(summariesFile)
      decode(json, SUMMARIES_SERIALIZER)
    } catch (e: IOException) {
      log.e(e) { "Failed reading summaries from $summariesFile" }
      emptyList()
    } catch (e: SerializationException) {
      log.e(e) { "Failed decoding summaries from $summariesFile" }
      emptyList()
    }
  }

  override suspend fun theme(repo: CustomThemeRepo): CustomColors? {
    val themeFile = repo.themeFile()
    val exists = withContext(contexts.io) { fileSystem.exists(themeFile) }
    if (!exists) {
      return null
    }

    return try {
      val json = read(themeFile)
      decode(json, THEME_SERIALIZER)
    } catch (e: IOException) {
      log.e(e) { "Failed reading theme from $themeFile" }
      null
    } catch (e: SerializationException) {
      log.e(e) { "Failed decoding theme from $themeFile" }
      null
    }
  }

  override fun localThemes(): Flow<List<CustomColors>> = localThemesVersion.map { _ ->
    val repos =
      withContext(contexts.io) {
        fileSystem
          .listOrEmpty(localThemesDir)
          .filter { it.isRegularFile && it.name.endsWith(JSON_SUFFIX) }
          .map { CustomThemeRepo.local(it.name.removeSuffix(JSON_SUFFIX)) }
      }
    repos.mapNotNull { theme(it) }
  }

  override fun downloadedThemes(): Flow<List<CustomColors>> = downloadedThemesVersion.map { _ ->
    repos().mapNotNull { theme(it) }
  }

  override suspend fun save(summaries: List<CustomThemeSummary>) {
    try {
      val encoded = encode(summaries, SUMMARIES_SERIALIZER)
      write(encoded, summariesFile)
    } catch (e: IOException) {
      log.e(e) { "Failed writing summaries to $summariesFile" }
    } catch (e: SerializationException) {
      log.e(e) { "Failed encoding summaries to $summariesFile" }
    }
  }

  override suspend fun save(theme: CustomColors) {
    require(theme is JsonCustomColors) { "Invalid custom theme: $theme" }
    val themeFile = theme.repo.themeFile()

    try {
      val encoded = encode(theme, THEME_SERIALIZER)
      write(encoded, themeFile)
      theme.repo.version().update { it + 1 }
    } catch (e: IOException) {
      log.e(e) { "Failed writing theme to $themeFile" }
    } catch (e: SerializationException) {
      log.e(e) { "Failed encoding theme to $themeFile" }
    }
  }

  override suspend fun delete(repo: CustomThemeRepo) {
    val themeFile = repo.themeFile()
    try {
      withContext(contexts.io) { fileSystem.delete(themeFile) }
      repo.version().update { it + 1 }
    } catch (e: IOException) {
      log.e(e) { "Failed deleting theme $themeFile" }
    }
  }

  override suspend fun clear() {
    withContext(contexts.io) {
      fileSystem.delete(summariesFile)
      fileSystem.deleteRecursively(themesDir)
      fileSystem.createDirectory(themesDir)
    }
    downloadedThemesVersion.update { it + 1 }
  }

  private fun CustomThemeRepo.version() =
    if (isLocal) localThemesVersion else downloadedThemesVersion

  private suspend fun <T> encode(value: T, serializer: SerializationStrategy<T>): String =
    withContext(contexts.default) { ThemeJson.encodeToString(serializer, value) }

  private suspend fun <T> decode(encoded: String, serializer: DeserializationStrategy<T>): T =
    withContext(contexts.default) { ThemeJson.decodeFromString(serializer, encoded) }

  private suspend fun write(encoded: String, path: Path) {
    withContext(contexts.io) {
      path.parent?.let(fileSystem::createDirectories)
      fileSystem.sink(path).buffer().use { it.writeUtf8(encoded) }
    }
  }

  private suspend fun read(path: Path): String =
    withContext(contexts.io) { fileSystem.source(path).buffer().use { it.readUtf8() } }

  // The directories can be deleted from under us, e.g. by clearing all files in storage settings
  private fun FileSystem.listOrEmpty(dir: Path): List<Path> = listOrNull(dir).orEmpty()

  private fun CustomThemeRepo.themeFile() =
    if (isLocal) {
      localThemesDir / "$repoName$JSON_SUFFIX"
    } else {
      themesDir / userName / "$repoName$JSON_SUFFIX"
    }

  companion {
    private const val JSON_SUFFIX = ".json"
    private val SUMMARIES_SERIALIZER = ListSerializer(CustomThemeSummary.serializer())
    private val THEME_SERIALIZER = JsonCustomColors.serializer()
  }
}

package aktual.theme

import aktual.api.client.ThemeApi
import aktual.core.model.ThemeId
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import aktual.log
import aktual.prefs.ThemePreferences
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

@ContributesBinding(AppScope::class)
class ThemeResolverImpl
internal constructor(
  private val preferences: ThemePreferences,
  private val api: ThemeApi,
  private val cache: CustomThemeCache,
) : ThemeResolver {
  override fun activeColors(isSystemInDarkTheme: Boolean): Flow<Colors> =
    combine(
        preferences.useSystemDefault.asFlow(),
        preferences.dayTheme.asFlow(),
        preferences.nightTheme.asFlow(),
        preferences.constantTheme.asFlow(),
      ) { useSystemDefault, dayThemeId, nightThemeId, customThemeId ->
        if (useSystemDefault) {
          if (isSystemInDarkTheme) nightThemeId else dayThemeId
        } else {
          customThemeId ?: DarkColors.id
        }
      }
      // Re-resolve when a local theme changes, so edits to the active one show straight away
      .combine(cache.localThemes()) { id, _ -> resolveWithFallback(id, isSystemInDarkTheme) }
      .distinctUntilChanged()

  override suspend fun resolve(id: ThemeId): Colors? {
    Colors.Defaults.firstOrNull { it.id == id }
      ?.let {
        return it
      }
    val repo = id.toRepo() ?: return null
    return cache.theme(repo)
  }

  private suspend fun resolveWithFallback(id: ThemeId, isSystemInDarkTheme: Boolean): Colors {
    resolve(id)?.let {
      return it
    }
    val repo = id.toRepo()
    if (repo == null) {
      log.e { "Failed to convert '$id' to a custom theme repository" }
      return LightColors
    }
    if (repo.isLocal) {
      log.w { "Local theme $repo not found" }
      return fallback(isSystemInDarkTheme)
    }
    return fetchAndCache(repo, isSystemInDarkTheme)
  }

  private suspend fun fetchAndCache(repo: CustomThemeRepo, isSystemInDarkTheme: Boolean): Colors {
    return runSuspendCatching { fetch(repo, isSystemInDarkTheme) }
      .getOrElse { e ->
        val default = fallback(isSystemInDarkTheme)
        log.w(e) { "Failed fetching theme from $repo, returning $default" }
        default
      }
  }

  private suspend fun fetch(repo: CustomThemeRepo, isSystemInDarkTheme: Boolean): Colors {
    val summaries = cache.summaries().ifEmpty { api.fetchCatalog() }
    val summary = summaries.firstOrNull { it.repo == repo } ?: return fallback(isSystemInDarkTheme)
    val theme = api.fetchTheme(summary)
    cache.save(theme)
    return theme
  }

  private fun ThemeId.toRepo(): CustomThemeRepo? {
    if ('/' !in value) return null
    val parts = value.split('/')
    if (parts.size != 2) return null
    return CustomThemeRepo(userName = parts[0], repoName = parts[1])
  }

  private fun fallback(isSystemInDarkTheme: Boolean): DefaultColors =
    if (isSystemInDarkTheme) DarkColors else LightColors
}

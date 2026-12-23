package aktual.about.vm

import aktual.theme.CustomColors
import aktual.theme.CustomThemeCache
import aktual.theme.CustomThemeRepo
import aktual.theme.CustomThemeSummary
import kotlinx.coroutines.flow.Flow

internal object UnusedCustomThemeCache : CustomThemeCache {
  override suspend fun repos(): List<CustomThemeRepo> = error("Unused")

  override suspend fun summaries(): List<CustomThemeSummary> = error("Unused")

  override suspend fun theme(repo: CustomThemeRepo): CustomColors? = error("Unused")

  override fun localThemes(): Flow<List<CustomColors>> = error("Unused")

  override fun downloadedThemes(): Flow<List<CustomColors>> = error("Unused")

  override suspend fun save(summaries: List<CustomThemeSummary>) = error("Unused")

  override suspend fun save(theme: CustomColors) = error("Unused")

  override suspend fun delete(repo: CustomThemeRepo) = error("Unused")

  override suspend fun clear() = error("Unused")
}

package aktual.prefs.vm.theme

import aktual.core.model.ThemeId
import aktual.prefs.vm.BooleanPreference
import aktual.theme.Colors
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

@Immutable
value class ThemeSettingsState(
  val useSystemDefault: BooleanPreference,
  val lightTheme: SystemThemePicker,
  val darkTheme: SystemThemePicker,
  val constantTheme: ThemeId?,
  val localThemes: ImmutableList<LocalTheme>,
  // Filtered and sorted by catalogOptions
  val catalog: CatalogState,
  val catalogOptions: CatalogOptions,
  // One while a single theme is used, or the light then dark theme while matching the system
  val previews: ImmutableList<ThemePreview>,
  // Names of the local and catalog themes. Built-in names come from the UI's strings
  val customThemeNames: ImmutableMap<ThemeId, String>,
)

@Immutable
value class ThemePreview(
  val id: ThemeId,
  val mode: ThemePreviewMode,
  // Null until the theme has been downloaded and read from disk
  val swatch: ThemeSwatch?,
)

enum class ThemePreviewMode {
  Always,
  Day,
  Night,
}

@Immutable value class LocalTheme(val id: ThemeId, val name: String, val swatch: ThemeSwatch)

// A few colours that tell themes apart at a glance
@Immutable
value class ThemeSwatch(
  val background: Color,
  val text: Color,
  val surface: Color,
  val surfaceBorder: Color,
  val surfaceText: Color,
  val positive: Color,
  val negative: Color,
  val accent: Color,
  val accentText: Color,
)

fun Colors.swatch(): ThemeSwatch =
  ThemeSwatch(
    background = pageBackground,
    text = pageText,
    surface = settingsCardBackground,
    surfaceBorder = settingsCardBorder,
    surfaceText = settingsCardText,
    positive = numberPositive,
    negative = numberNegative,
    accent = buttonPrimaryBackground,
    accentText = buttonPrimaryText,
  )

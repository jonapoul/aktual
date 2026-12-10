package aktual.prefs.ui.theme

import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.MidnightColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun theme() =
    readmeScreenshot(
      "feature_settings_theme",
      budgetName = Demo.BUDGET_NAME,
      colors = MidnightColors,
    ) {
      ThemeSettingsScaffold(
        state = previewThemeSettingsState(useSystemDefault = true),
        onAction = {},
      )
    }
}

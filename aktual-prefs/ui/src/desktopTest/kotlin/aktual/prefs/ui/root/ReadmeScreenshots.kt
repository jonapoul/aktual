package aktual.prefs.ui.root

import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun settings() =
    readmeScreenshot("feature_settings", budgetName = "Demo Budget", colors = DarkColors) {
      SettingsScaffold(budgetName = "Demo Budget", showUpdateSettings = true, onAction = {})
    }
}

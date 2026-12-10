package aktual.prefs.ui.root

import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun settings() =
    readmeScreenshot("feature_settings", budgetName = Demo.BUDGET_NAME, colors = DarkColors) {
      SettingsScaffold(budgetName = Demo.BUDGET_NAME, showUpdateSettings = true, onAction = {})
    }
}

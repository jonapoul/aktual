package aktual.budget.list.ui

import aktual.test.readme.readmeScreenshot
import aktual.theme.LightColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun budgetList() =
    readmeScreenshot("feature_budget_list", showBottomBar = true, colors = LightColors) {
      ListBudgetsScaffold(
        state = PreviewSuccessState,
        serverName = "actual.mywebsite.com",
        onAction = {},
      )
    }
}

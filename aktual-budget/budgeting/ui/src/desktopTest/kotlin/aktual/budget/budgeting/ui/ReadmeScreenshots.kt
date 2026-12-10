package aktual.budget.budgeting.ui

import aktual.test.readme.readmeScreenshot
import aktual.theme.MidnightColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun budget() =
    readmeScreenshot("feature_budget", budgetName = "Demo Budget", colors = MidnightColors) {
      BudgetScaffold(state = PREVIEW_ENVELOPE, onAction = {}, isCompact = true)
    }
}

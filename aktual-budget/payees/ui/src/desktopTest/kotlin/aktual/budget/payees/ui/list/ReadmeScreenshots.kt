package aktual.budget.payees.ui.list

import aktual.budget.payees.vm.list.Success
import aktual.test.readme.readmeScreenshot
import aktual.theme.LightColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun payees() =
    readmeScreenshot("feature_payees", budgetName = "Demo Budget", colors = LightColors) {
      ListPayeesScaffold(state = Success(PayeesPreview.all), onAction = {})
    }
}

package aktual.prefs.ui.amounts

import aktual.prefs.vm.BooleanPreference
import aktual.prefs.vm.ListPreference
import aktual.prefs.vm.amounts.AmountSettingsState
import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.LightColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun amounts() =
    readmeScreenshot(
      "feature_settings_amounts",
      budgetName = Demo.BUDGET_NAME,
      colors = LightColors,
    ) {
      AmountSettingsScaffold(
        onBack = {},
        state =
          AmountSettingsState(
            budgetName = Demo.BUDGET_NAME,
            numberFormat = ListPreference(DotComma),
            hideFraction = BooleanPreference(false),
            currency = ListPreference(Euro),
            symbolPosition = ListPreference(AfterAmount),
            spaceBetweenAmountAndSymbol = BooleanPreference(true),
          ),
      )
    }
}

package aktual.budget.banksync.ui

import aktual.budget.banksync.vm.link.LinkTarget
import aktual.budget.banksync.vm.providers.BankSyncProviderItem
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import aktual.theme.LightColors
import aktual.theme.MidnightColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class ReadmeScreenshots {
  @Test
  fun providers() =
    readmeScreenshot(
      "feature_banksync_providers",
      budgetName = Demo.BUDGET_NAME,
      colors = DarkColors,
    ) {
      BankSyncProvidersScaffold(
        state =
          PreviewLoaded.copy(
            providers =
              persistentListOf(
                BankSyncProviderItem(GoCardless, Configured),
                BankSyncProviderItem(EnableBanking, NotConfigured),
                BankSyncProviderItem(SimpleFin, Configured),
                BankSyncProviderItem(PluggyAi, NotConfigured),
                BankSyncProviderItem(Akahu, NotConfigured),
              ),
          ),
        onAction = {},
      )
    }

  @Test
  fun link() =
    readmeScreenshot("feature_banksync_link", budgetName = Demo.BUDGET_NAME, colors = LightColors) {
      LinkBankAccountScaffold(state = previewLogin(target = LinkTarget.New()), onAction = {})
    }

  @Test
  fun settings() =
    readmeScreenshot(
      "feature_banksync_settings",
      budgetName = Demo.BUDGET_NAME,
      colors = MidnightColors,
    ) {
      BankSyncSettingsScaffold(
        state = PreviewEditing.copy(accountName = Accounts.HSBC, hasChanges = false),
        onAction = {},
      )
    }
}

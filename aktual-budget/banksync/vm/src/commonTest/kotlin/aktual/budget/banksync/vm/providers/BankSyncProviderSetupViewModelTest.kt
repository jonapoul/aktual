package aktual.budget.banksync.vm.providers

import aktual.api.model.account.FailureReason
import aktual.api.model.banksync.BankSyncSecret
import aktual.api.model.banksync.SecretResponse.Failed
import aktual.budget.banksync.domain.BankSyncProviderSetupImpl
import aktual.budget.banksync.vm.FakeEnableBankingApi
import aktual.budget.banksync.vm.FakeSecretsApi
import aktual.budget.banksync.vm.providers.SetupError.Other
import aktual.budget.model.AccountSyncSource
import aktual.core.model.BudgetServer
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class BankSyncProviderSetupViewModelTest {
  private val secrets = FakeSecretsApi()
  private val enableBanking = FakeEnableBankingApi()

  @Test
  fun `Saving needs every credential`() = runTest {
    val viewModel = createViewModel(EnableBanking)

    viewModel.state.test {
      assertThat(awaitItem())
        .isEqualTo(
          BankSyncProviderSetupState(
            source = EnableBanking,
            fields =
              persistentListOf(
                SetupField(EnableBankingApplicationId),
                SetupField(EnableBankingSecretKey),
              ),
            redirectUrl = "https://test.server.com/enablebanking/auth_callback",
          ),
        )
      viewModel.setValue(EnableBankingApplicationId, "app")
      assertThat(awaitItem().canSave).isFalse()
      viewModel.setValue(EnableBankingSecretKey, "pem")
      assertThat(awaitItem().canSave).isTrue()
    }
  }

  @Test
  fun `Saves the credentials`() = runTest {
    val viewModel = createViewModel(SimpleFin)
    viewModel.setValue(SimpleFinToken, "token")

    viewModel.events.test {
      viewModel.save()
      assertThat(awaitItem()).isEqualTo(Saved)
    }
    assertThat(secrets.set)
      .containsExactly(
        BankSyncSecret.SimpleFinToken to "token",
        BankSyncSecret.SimpleFinAccessKey to null,
      )
    assertThat(viewModel.state.value.redirectUrl).isNull()
  }

  @Test
  fun `Shows why Enable Banking rejected the credentials`() = runTest {
    enableBanking.configureResponse =
      Failed(FailureReason("CONFIGURATION_FAILED"), "Invalid application ID")
    val viewModel = createViewModel(EnableBanking)
    viewModel.setValue(EnableBankingApplicationId, "app")
    viewModel.setValue(EnableBankingSecretKey, "pem")

    viewModel.state.test {
      skipItems(1)
      viewModel.save()
      assertThat(awaitItem().isSaving).isTrue()
      val failed = awaitItem()
      assertThat(failed.isSaving).isFalse()
      assertThat(failed.error).isEqualTo(Other("Invalid application ID"))
    }
    assertThat(enableBanking.configured).containsExactly("app" to "pem")
    assertThat(secrets.set).isEmpty()
  }

  @Test
  fun `Only admins can save`() = runTest {
    secrets.response = Failed(NotAdmin, details = "Admins only")
    val viewModel = createViewModel(SimpleFin)
    viewModel.setValue(SimpleFinToken, "token")

    viewModel.state.test {
      skipItems(1)
      viewModel.save()
      skipItems(1)
      assertThat(awaitItem().error).isEqualTo(NotAdmin)
      // Editing clears the error
      viewModel.setValue(SimpleFinToken, "other")
      assertThat(awaitItem().error).isNull()
    }
  }

  @Test
  fun `Saving without access to the budget`() = runTest {
    secrets.response =
      Failed(FileAccessDenied, details = "You don't have permissions over this file")
    val viewModel = createViewModel(SimpleFin)
    viewModel.setValue(SimpleFinToken, "token")

    viewModel.state.test {
      skipItems(1)
      viewModel.save()
      skipItems(1)
      assertThat(awaitItem().error).isEqualTo(NoBudgetAccess)
    }
  }

  private fun TestScope.createViewModel(source: AccountSyncSource): BankSyncProviderSetupViewModel {
    return BankSyncProviderSetupViewModel(
      source = source,
      setup = BankSyncProviderSetupImpl(secrets, enableBanking),
      server = BudgetServer.Remote(ServerUrl(Https, "test.server.com"), Token("token")),
      viewModelContext = viewModelContext,
    )
  }
}

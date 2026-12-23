package aktual.account.vm

import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.Password
import aktual.test.TestBuildConfig
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class BootstrapViewModelTest {
  private var result: BootstrapState.Failure? = null
  private val submitted = mutableListOf<Password>()

  private val bootstrapper = ServerBootstrapper { password ->
    submitted += password
    result
  }

  @Test
  fun `Can only submit once both passwords are entered`() = runTest {
    val viewModel = buildViewModel()
    viewModel.canSubmit.test {
      assertThatNextEmissionIsEqualTo(false)

      viewModel.setPassword1(PASSWORD)
      expectNoEvents()

      viewModel.setPassword2(PASSWORD)
      assertThatNextEmissionIsEqualTo(true)
    }
  }

  @Test
  fun `Logs in once the password is set`() = runTest {
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.loggedIn.test {
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(Unit)
    }
    viewModel.state.test { assertThatNextEmissionIsEqualTo(Loading) }
    assertThat(submitted).containsExactly(PASSWORD)
  }

  @Test
  fun `Editing a password clears the failure`() = runTest {
    result = NetworkFailure
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(NetworkFailure)

      viewModel.setPassword1(PASSWORD)
      expectNoEvents()

      viewModel.setPassword1(Password("another"))
      assertThatNextEmissionIsEqualTo(null)
    }
  }

  @Test
  fun `Shows mismatched passwords when leaving the confirm field`() = runTest {
    val viewModel = buildViewModel()
    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)

      viewModel.setPassword1(PASSWORD)
      viewModel.onLeaveConfirmPassword()
      expectNoEvents()

      viewModel.setPassword2(Password("different"))
      viewModel.onLeaveConfirmPassword()
      assertThatNextEmissionIsEqualTo(PasswordsDontMatch)
    }
  }

  @Test
  fun `Doesn't send mismatched passwords`() = runTest {
    val viewModel = buildViewModel()
    viewModel.setPassword1(PASSWORD)
    viewModel.setPassword2(Password("different"))

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(PasswordsDontMatch)
    }
    assertThat(submitted).isEmpty()
  }

  private fun TestScope.buildViewModel() =
    BootstrapViewModel(
      versionsStateHolder = AktualVersionsStateHolder(TestBuildConfig),
      serverUrl = Demo,
      bootstrapper = bootstrapper,
      viewModelContext = viewModelContext,
    )

  private fun BootstrapViewModel.enterPasswords() {
    setPassword1(PASSWORD)
    setPassword2(PASSWORD)
  }

  private companion object {
    val PASSWORD = Password("new")
  }
}

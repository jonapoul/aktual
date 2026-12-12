package aktual.account.vm

import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.Password
import aktual.core.model.Token
import aktual.test.TestBuildConfig
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class ChangePasswordViewModelTest {
  private val passwordChanger = mockk<PasswordChanger>()
  private val loginRequester = mockk<LoginRequester>()

  @Test
  fun `Can only submit once every password is entered`() = runTest {
    val viewModel = buildViewModel()
    viewModel.canSubmit.test {
      assertThatNextEmissionIsEqualTo(false)

      viewModel.setPassword1(NEW)
      viewModel.setPassword2(NEW)
      expectNoEvents()

      viewModel.setCurrentPassword(CURRENT)
      assertThatNextEmissionIsEqualTo(true)

      viewModel.setPassword2(Empty)
      assertThatNextEmissionIsEqualTo(false)
    }
  }

  @Test
  fun `Signs back in with the new password`() = runTest {
    coEvery { passwordChanger.submit(NEW, CURRENT) } returns Success
    coEvery { loginRequester.logIn(NEW) } returns LoginResult.Success(TOKEN)
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.token.test {
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(TOKEN)
    }
  }

  @Test
  fun `Shows a wrong current password`() = runTest {
    coEvery { passwordChanger.submit(NEW, CURRENT) } returns InvalidCurrentPassword
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(InvalidCurrentPassword)
    }
    coVerify(exactly = 0) { loginRequester.logIn(any(), any()) }
  }

  @Test
  fun `Shows when signing back in fails`() = runTest {
    coEvery { passwordChanger.submit(NEW, CURRENT) } returns Success
    coEvery { loginRequester.logIn(NEW) } coAnswers
      {
        delay(1.seconds)
        LoginResult.NetworkFailure("offline")
      }
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Success)
      assertThatNextEmissionIsEqualTo(SignInFailed)
    }
  }

  @Test
  fun `Shows mismatched passwords when leaving the confirm field`() = runTest {
    val viewModel = buildViewModel()
    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)

      viewModel.setPassword1(NEW)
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
    viewModel.enterPasswords()
    viewModel.setPassword2(Password("different"))

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(PasswordsDontMatch)
    }
    coVerify(exactly = 0) { passwordChanger.submit(any(), any()) }
  }

  @Test
  fun `Editing a password clears the failure`() = runTest {
    coEvery { passwordChanger.submit(NEW, CURRENT) } returns InvalidCurrentPassword
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(InvalidCurrentPassword)

      viewModel.setCurrentPassword(CURRENT)
      expectNoEvents()

      viewModel.setCurrentPassword(Password("another"))
      assertThatNextEmissionIsEqualTo(null)
    }
  }

  private fun TestScope.buildViewModel() =
    ChangePasswordViewModel(
      versionsStateHolder = AktualVersionsStateHolder(TestBuildConfig),
      passwordChanger = passwordChanger,
      loginRequester = loginRequester,
      viewModelContext = viewModelContext,
    )

  private fun ChangePasswordViewModel.enterPasswords() {
    setCurrentPassword(CURRENT)
    setPassword1(NEW)
    setPassword2(NEW)
  }

  private companion object {
    val CURRENT = Password("old")
    val NEW = Password("new")
    val TOKEN = Token("abc123")
  }
}

package aktual.account.vm

import aktual.core.model.AktualVersionsStateHolder
import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.Token
import aktual.prefs.AppPreferences
import aktual.prefs.AppPreferencesImpl
import aktual.test.FakeRunLevelController
import aktual.test.TestBuildConfig
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class ChangePasswordViewModelTest {
  private var changeResult: ChangePasswordResult = Success
  private val changes = mutableListOf<Pair<Password, Password>>()
  private val passwordChanger = PasswordChanger { password, currentPassword ->
    changes += password to currentPassword
    changeResult
  }
  private val loginRequester = FakeLoginRequester()
  private val runLevels = FakeRunLevelController()
  private lateinit var preferences: AppPreferences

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
    changeResult = Success
    loginRequester.onLogIn = { LoginResult.Success(TOKEN) }
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.token.test {
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(TOKEN)
    }
    assertThat(changes).containsExactly(NEW to CURRENT)
    assertThat(loginRequester.passwordLogins).containsExactly(NEW to LoginMethod.Password)
  }

  @Test
  fun `Shows a wrong current password`() = runTest {
    changeResult = InvalidCurrentPassword
    val viewModel = buildViewModel()
    viewModel.enterPasswords()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.submit()
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(InvalidCurrentPassword)
    }
    assertThat(loginRequester.passwordLogins).isEmpty()
  }

  @Test
  fun `Shows when signing back in fails`() = runTest {
    changeResult = Success
    loginRequester.onLogIn = {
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
    assertThat(changes).isEmpty()
  }

  @Test
  fun `Editing a password clears the failure`() = runTest {
    changeResult = InvalidCurrentPassword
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

  @Test
  fun `Signing out drops the old token`() = runTest {
    val viewModel = buildViewModel()
    preferences.token.set(TOKEN)

    viewModel.signedOut.test {
      viewModel.signOut()
      assertThatNextEmissionIsEqualTo(Unit)
    }

    assertThat(preferences.token.get()).isNull()
    assertThat(runLevels.logOuts).isEqualTo(1)
  }

  private fun TestScope.buildViewModel(): ChangePasswordViewModel {
    preferences = AppPreferencesImpl(buildPreferences(unconfinedDispatcher))
    return ChangePasswordViewModel(
      versionsStateHolder = AktualVersionsStateHolder(TestBuildConfig),
      serverUrl = Demo,
      passwordChanger = passwordChanger,
      loginRequester = loginRequester,
      preferences = preferences,
      runLevels = runLevels,
      viewModelContext = viewModelContext,
    )
  }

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

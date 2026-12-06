package aktual.budget.sync.vm

import aktual.api.client.SyncApiImpl
import aktual.budget.encryption.BufferDecrypterImpl
import aktual.budget.encryption.DecryptResult.DecryptedFile
import aktual.budget.encryption.DecryptResult.MissingKey
import aktual.budget.encryption.FileDecrypter
import aktual.budget.model.BudgetId
import aktual.budget.sync.vm.KeyPasswordState.Active
import aktual.budget.sync.vm.KeyPasswordState.Inactive
import aktual.budget.sync.vm.SyncStep.ValidatingDatabase
import aktual.budget.utils.BudgetImporter
import aktual.budget.utils.ImportResult
import aktual.core.model.AktualJson
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.di.RunLevelController
import aktual.prefs.KeyPreferencesImpl
import aktual.test.TemporaryFolder
import aktual.test.buildPreferences
import aktual.test.respondJson
import aktual.test.testBudgetFiles
import aktual.test.testHttpClient
import aktual.test.viewModelContext
import alakazam.test.TestCoroutineContexts
import alakazam.test.standardDispatcher
import androidx.lifecycle.viewModelScope
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.headersOf
import io.mockk.mockk
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import okio.FileSystem.Companion.SYSTEM

class SyncBudgetViewModelTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  private val imported = CompletableDeferred<BudgetId>()

  private fun runVmTest(action: suspend TestScope.(SyncBudgetViewModel) -> Unit) = runTest {
    val contexts = TestCoroutineContexts(standardDispatcher)
    val keyPreferences = KeyPreferencesImpl(buildPreferences())
    val files = testBudgetFiles(temporaryFolder)

    val engine = MockEngine { request ->
      when (request.url.encodedPath) {
        "/sync/get-user-file-info" -> respondJson(USER_FILE_RESPONSE)
        "/sync/user-get-key" -> respondJson(TEST_KEY_RESPONSE)
        "/sync/download-user-file" ->
          respond(
            content = FILE_CONTENT,
            status = OK,
            headers = headersOf("Content-Length", FILE_CONTENT.size.toString()),
          )
        else -> error("Unexpected request to ${request.url}")
      }
    }
    val syncApi = SyncApiImpl(testHttpClient(engine, AktualJson), SYSTEM, SERVER_URL)

    // Only decrypts once the key has been stored, like the real one
    val decrypter = FileDecrypter { _, meta, path ->
      if (keyPreferences[meta.keyId] == null) MissingKey else DecryptedFile(path)
    }

    // Stops after recording the import, so the test doesn't need a real budget graph
    val importer = BudgetImporter { id, _, _, _ ->
      imported.complete(id)
      ImportResult.OtherFailure("Stopped by test")
    }

    val runLevelController = mockk<RunLevelController>()
    val viewModel =
      SyncBudgetViewModel(
        budgetId = BUDGET_ID,
        fileDownloader = BudgetFileDownloader(contexts, files, syncApi, TOKEN, SERVER_URL),
        infoFetcher = BudgetInfoFetcher(TOKEN, syncApi, contexts),
        decrypter =
          BudgetDecrypter(
            decrypter = decrypter,
            files = files,
            keyFetcher =
              KeyFetcher(
                TOKEN,
                syncApi,
                contexts,
                keyPreferences,
                BufferDecrypterImpl(contexts, keyPreferences),
              ),
            keyPreferences = keyPreferences,
          ),
        importer =
          DownloadedBudgetImporter(
            importer = importer,
            serverUrl = SERVER_URL,
            calendar = { LocalDate(2026, 1, 1) },
            runLevelController = runLevelController,
          ),
        files = files,
        runLevelController = runLevelController,
        viewModelContext = viewModelContext,
      )

    try {
      action(viewModel)
    } finally {
      viewModel.viewModelScope.cancel()
      engine.close()
    }
  }

  @Test
  fun `Missing key asks for the password`() = runVmTest { viewModel ->
    viewModel.passwordState.test {
      assertThat(awaitItem()).isEqualTo(Inactive)
      assertThat(awaitItem()).isEqualTo(Active(Empty))
    }

    assertThat(viewModel.stepStates.value[ValidatingDatabase]).isEqualTo(NeedsPassword)
    runCurrent()
    viewModel.overallState.test {
      assertThat(awaitItem()).isEqualTo(NeedsPassword)
    }
  }

  @Test
  fun `Confirming an empty password does nothing`() = runVmTest { viewModel ->
    viewModel.passwordState.test {
      assertThat(awaitItem()).isEqualTo(Inactive)
      assertThat(awaitItem()).isEqualTo(Active(Empty))

      viewModel.confirmKeyPassword()
      runCurrent()
      expectNoEvents()
    }

    assertThat(viewModel.stepStates.value[ValidatingDatabase]).isEqualTo(NeedsPassword)
  }

  @Test
  fun `Wrong password keeps the prompt open`() = runVmTest { viewModel ->
    val wrong = Password("wrong")
    viewModel.passwordState.test {
      assertThat(awaitItem()).isEqualTo(Inactive)
      assertThat(awaitItem()).isEqualTo(Active(Empty))

      viewModel.enterKeyPassword(wrong)
      assertThat(awaitItem()).isEqualTo(Active(wrong))

      viewModel.confirmKeyPassword()
      assertThat(awaitItem()).isEqualTo(Inactive)
      assertThat(awaitItem()).isEqualTo(Active(wrong, isWrong = true))
    }

    assertThat(viewModel.stepStates.value[ValidatingDatabase]).isEqualTo(NeedsPassword)
  }

  @Test
  fun `Correct password goes on to import the budget`() = runVmTest { viewModel ->
    viewModel.passwordState.test {
      assertThat(awaitItem()).isEqualTo(Inactive)
      assertThat(awaitItem()).isEqualTo(Active(Empty))

      viewModel.enterKeyPassword(TEST_KEY_PASSWORD)
      assertThat(awaitItem()).isEqualTo(Active(TEST_KEY_PASSWORD))

      viewModel.confirmKeyPassword()
      assertThat(awaitItem()).isEqualTo(Inactive)
    }

    assertThat(imported.await()).isEqualTo(BUDGET_ID)
  }

  private companion object {
    val BUDGET_ID = BudgetId("b328186c-c819-4333-959b-04f676c1ee46")
    val TOKEN = Token("abc-123")
    val SERVER_URL = ServerUrl("https://website.com")
    val FILE_CONTENT = ByteArray(1024) { it.toByte() }

    val USER_FILE_RESPONSE =
      """
      {
        "status": "ok",
        "data": {
          "deleted": 0,
          "fileId": "b328186c-c819-4333-959b-04f676c1ee46",
          "groupId": "afb25fc0-b294-4f71-ae8f-ce1e4a8fec10",
          "name": "Main Budget",
          "encryptMeta": {
            "keyId": "${TEST_KEY_ID.value}",
            "algorithm": "aes-256-gcm",
            "iv": "7tzgaLCrSFxVfzZR",
            "authTag": "25nafe0UpzehRCks/xQjoB=="
          },
          "usersWithAccess": []
        }
      }
      """
        .trimIndent()
  }
}

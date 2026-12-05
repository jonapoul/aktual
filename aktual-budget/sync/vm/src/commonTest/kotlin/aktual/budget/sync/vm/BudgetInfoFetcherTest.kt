package aktual.budget.sync.vm

import aktual.api.client.SyncApiImpl
import aktual.api.model.account.FailureReason
import aktual.api.model.sync.EncryptMeta
import aktual.api.model.sync.UserFile
import aktual.budget.model.BudgetId
import aktual.budget.sync.vm.BudgetInfoFetcher.Result
import aktual.core.model.AktualJson
import aktual.core.model.KeyId
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.base64
import aktual.test.emptyMockEngine
import aktual.test.respondJson
import aktual.test.testHttpClient
import alakazam.test.TestCoroutineContexts
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.matchesPredicate
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import java.net.NoRouteToHostException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class BudgetInfoFetcherTest {
  private lateinit var budgetInfoFetcher: BudgetInfoFetcher
  private lateinit var mockEngine: MockEngine.Queue

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  private fun runFetcherTest(action: suspend TestScope.() -> Unit) = runTest {
    mockEngine = emptyMockEngine()
    val syncApi =
      SyncApiImpl(
        client = testHttpClient(mockEngine, AktualJson),
        fileSystem = SYSTEM,
        serverUrl = SERVER_URL,
      )

    budgetInfoFetcher =
      BudgetInfoFetcher(
        token = TOKEN,
        syncApi = syncApi,
        contexts = TestCoroutineContexts(StandardTestDispatcher(testScheduler)),
      )
    action()
  }

  @Test
  fun `Handle success`() = runFetcherTest {
    // given
    val response =
      """
      {
          "status": "ok",
          "data": {
              "deleted": 0,
              "fileId": "b328186c-c819-4333-959b-04f676c1ee46",
              "groupId": "afb25fc0-b294-4f71-ae8f-ce1e4a8fec10",
              "name": "Main Budget",
              "encryptMeta": {
                  "keyId": "2a66f5de-c530-4c06-8103-a48f26a0ce44",
                  "algorithm": "aes-256-gcm",
                  "iv": "7tzgaLCrSFxVfzZR",
                  "authTag": "25nafe0UpzehRCks/xQjoB=="
              },
              "usersWithAccess": []
          }
      }
      """
        .trimIndent()
    mockEngine += { respondJson(response) }

    // then
    val userFile =
      UserFile(
        deleted = 0,
        fileId = BudgetId("b328186c-c819-4333-959b-04f676c1ee46"),
        groupId = "afb25fc0-b294-4f71-ae8f-ce1e4a8fec10",
        name = "Main Budget",
        encryptKeyId = null,
        owner = null,
        usersWithAccess = emptyList(),
        encryptMeta =
          EncryptMeta(
            keyId = KeyId("2a66f5de-c530-4c06-8103-a48f26a0ce44"),
            algorithm = "aes-256-gcm",
            iv = "7tzgaLCrSFxVfzZR".base64(),
            authTag = "25nafe0UpzehRCks/xQjoB==".base64(),
          ),
      )
    assertThatFetchResult().isEqualTo(Result.Success(userFile))
  }

  @Test
  fun `Handle HTTP failure`() = runFetcherTest {
    // given
    mockEngine += {
      respondJson(
        status = Unauthorized,
        content =
          """{ "status": "error", "reason": "unauthorized", "details": "token-not-found" }""",
      )
    }

    // then
    assertThatFetchResult().isEqualTo(Result.HttpFailure(Unauthorized))
  }

  @Test
  fun `Handle unexpected HTTP failure body`() = runFetcherTest {
    // given
    mockEngine += {
      respondJson(status = Unauthorized, content = """{ "unexpected-key": 123 }""")
    }

    // then
    assertThatFetchResult().isInstanceOf<Result.HttpFailure>().matchesPredicate {
      it.failureReason.reason.startsWith("http-")
    }
  }

  @Test
  fun `Handle HTML failure body`() = runFetcherTest {
    // given
    mockEngine += {
      respond(
        content = "<html>Forbidden</html>",
        status = Forbidden,
        headers = headersOf(HttpHeaders.ContentType, "text/html"),
      )
    }

    // then
    assertThatFetchResult().isEqualTo(Result.HttpFailure(FailureReason("http-403")))
  }

  @Test
  fun `Handle network error`() = runFetcherTest {
    // given
    mockEngine += { throw NoRouteToHostException() }

    // then
    assertThatFetchResult().isInstanceOf<Result.IOFailure>()
  }

  private suspend fun assertThatFetchResult() = assertThat(budgetInfoFetcher.fetch(BUDGET_ID))

  private companion object {
    val TOKEN = Token("abc-123")
    val BUDGET_ID = BudgetId("xyz-789")
    val SERVER_URL = ServerUrl("https://website.com")
  }
}

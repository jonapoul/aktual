package aktual.budget.sync.vm

import aktual.api.client.SyncApi
import aktual.api.client.SyncApiImpl
import aktual.api.model.account.FailureReason
import aktual.budget.encryption.BufferDecrypter
import aktual.budget.encryption.BufferDecrypterImpl
import aktual.budget.model.BudgetId
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.model.base64
import aktual.prefs.KeyPreferences
import aktual.prefs.KeyPreferencesImpl
import aktual.test.buildPreferences
import aktual.test.emptyMockEngine
import aktual.test.respondJson
import aktual.test.testHttpClient
import alakazam.test.TestCoroutineContexts
import alakazam.test.standardDispatcher
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class KeyFetcherTest {
  private lateinit var keyFetcher: KeyFetcher
  private lateinit var keyPreferences: KeyPreferences
  private lateinit var decrypter: BufferDecrypter

  private lateinit var mockEngine: MockEngine.Queue
  private lateinit var syncApi: SyncApi

  @BeforeTest
  fun before() {
    mockEngine = emptyMockEngine()
  }

  private fun TestScope.buildKeyFetcher() {
    val contexts = TestCoroutineContexts(standardDispatcher)
    val prefs = buildPreferences()
    keyPreferences = KeyPreferencesImpl(prefs)
    decrypter = BufferDecrypterImpl(contexts, keyPreferences)

    syncApi = SyncApiImpl(testHttpClient(mockEngine), SYSTEM, SERVER_URL)

    keyFetcher =
      KeyFetcher(
        token = TOKEN,
        syncApi = syncApi,
        contexts = contexts,
        keyPreferences = keyPreferences,
        decrypter = decrypter,
      )
  }

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  @Test
  fun `Fetch and test successfully`() = runTest {
    buildKeyFetcher()

    // given
    mockEngine += { respondJson(VALID_RESPONSE) }

    // when
    val result = keyFetcher(BUDGET_ID, CORRECT_PASSWORD)

    // then
    assertThat(result)
      .isEqualTo(FetchKeyResult.Success("KQWSxKj5Gc27pPk127N7QkIFxNJtopx0doU4O5pSWd0=".base64()))
  }

  @Test
  fun `Fetch and test key with stored derivation settings`() = runTest {
    buildKeyFetcher()

    // given
    mockEngine += { respondJson(KDF_RESPONSE) }

    // when
    val result = keyFetcher(BUDGET_ID, CORRECT_PASSWORD)

    // then
    assertThat(result)
      .isEqualTo(FetchKeyResult.Success("1dw84rCPjXTfcFXvqxAZg9HjIbGuOrYEDoiomeyBTuo=".base64()))
  }

  @Test
  fun `Unsupported derivation settings`() = runTest {
    buildKeyFetcher()

    // given
    mockEngine += { respondJson(KDF_RESPONSE.replace("pbkdf2-sha512", "argon2id")) }

    // when
    val result = keyFetcher(BUDGET_ID, CORRECT_PASSWORD)

    // then
    assertThat(result).isEqualTo(FetchKeyResult.UnsupportedKey)
  }

  @Test
  fun `HTML failure body`() = runTest {
    buildKeyFetcher()

    // given
    mockEngine += {
      respond(
        content = "<html>Forbidden</html>",
        status = Forbidden,
        headers = headersOf(HttpHeaders.ContentType, "text/html"),
      )
    }

    // when
    val result = keyFetcher(BUDGET_ID, CORRECT_PASSWORD)

    // then
    assertThat(result).isEqualTo(FetchKeyResult.ResponseFailure(FailureReason("http-403")))
  }

  private companion object {
    val BUDGET_ID = BudgetId("abc-123")
    val TOKEN = Token(value = "xyz-789")
    val SERVER_URL = ServerUrl(Https, "test.server.com")

    val CORRECT_PASSWORD = Password("P@ssw0rd!")

    val VALID_RESPONSE =
      """
      {
        "status": "ok",
        "data": {
          "id": "a57fc3bf-fa98-44f2-82b7-54b4755703a9",
          "salt": "1EqpueIJKQLC8Sbyfr0mH3Am+wyB0J6TTteJg/Yux0I=",
          "test": "{\"value\":\"CSoGSJ0+CX+sTq4xkaOBIVXoALreifDvbZ9Vwdx5R/yZPwwfoaMViDn/DH6J4mDuebTD5XF13z9PbzMw4hR4DJFD3OJKKtSDen0ozNfGxhQRELkGKLcsWMxzhjWDM1LQjRi9PUi2mEA=\",\"meta\":{\"keyId\":\"a57fc3bf-fa98-44f2-82b7-54b4755703a9\",\"algorithm\":\"aes-256-gcm\",\"iv\":\"dzrtFWZRScdJy6xq\",\"authTag\":\"hJodLzlWpyS4w9ZSn/iyfQ==\"}}"
        }
      }
      """
        .trimIndent()

    val KDF_RESPONSE =
      """
      {
        "status": "ok",
        "data": {
          "id": "6ea1a4f9-608f-4927-be9b-7641a0f584e7",
          "salt": "St0hYqTbF2caHKm4vqLjhhfJ7if06CdHlwi6JrOEnyc=",
          "test": "{\"value\":\"3btzktZbyc5erEULsAIK+igr4Iawnep0pW3T2cd7cZyOiV9iQ/L2RNrdVSBFjOeH17IGYYJ/pBEaDx2wgd1LCQ==\",\"meta\":{\"keyId\":\"6ea1a4f9-608f-4927-be9b-7641a0f584e7\",\"algorithm\":\"aes-256-gcm\",\"iv\":\"0zL1qRbDUflgSey4\",\"authTag\":\"OUE1B8UKrr13RW5FD4RWVQ==\"},\"kdf\":{\"algorithm\":\"pbkdf2-sha512\",\"iterations\":220000}}"
        }
      }
      """
        .trimIndent()
  }
}

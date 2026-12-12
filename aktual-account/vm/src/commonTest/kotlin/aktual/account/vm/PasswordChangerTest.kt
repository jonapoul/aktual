package aktual.account.vm

import aktual.api.client.AccountApiImpl
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.test.AccountResponses
import aktual.test.TestCoroutineContexts
import aktual.test.emptyMockEngine
import aktual.test.respondJson
import aktual.test.testHttpClient
import aktual.test.unconfinedDispatcher
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

internal class PasswordChangerTest {
  private lateinit var mockEngine: MockEngine.Queue

  @BeforeTest
  fun before() {
    mockEngine = emptyMockEngine()
  }

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  @Test
  fun `Sends the current and new passwords`() = runTest {
    mockEngine += { request ->
      assertThat(request.headers["X-ACTUAL-TOKEN"]).isEqualTo("abc123")
      assertThat(request.body)
        .isInstanceOf<TextContent>()
        .prop(TextContent::text)
        .transform { it.filterNot(Char::isWhitespace) }
        .isEqualTo("""{"password":"new","currentPassword":"old"}""")
      respondJson(AccountResponses.CHANGE_PASSWORD_SUCCESS_200)
    }

    assertThat(submit()).isEqualTo(Success)
  }

  @Test
  fun `Wrong current password`() = runTest {
    enqueueFailure(AccountResponses.CHANGE_PASSWORD_INVALID_CURRENT_400, BadRequest)

    assertThat(submit()).isEqualTo(InvalidCurrentPassword)
  }

  @Test
  fun `Too many attempts`() = runTest {
    enqueueFailure("""{ "status": "error", "reason": "too-many-requests" }""", TooManyRequests)

    assertThat(submit()).isEqualTo(TooManyRequests)
  }

  @Test
  fun `Other server failure`() = runTest {
    enqueueFailure(AccountResponses.CHANGE_PASSWORD_TOKEN_NOT_FOUND_401, Unauthorized)

    assertThat(submit()).isEqualTo(ChangePasswordResult.HttpFailure(401, "unauthorized"))
  }

  @Test
  fun `Failure that isn't from Actual`() = runTest {
    mockEngine += { respond("<html>Bad gateway</html>", BadGateway) }

    assertThat(submit()).isInstanceOf<ChangePasswordResult.OtherFailure>()
  }

  private fun enqueueFailure(body: String, status: HttpStatusCode) {
    mockEngine += { respondJson(body, status) }
  }

  private suspend fun TestScope.submit(): ChangePasswordResult =
    PasswordChanger(
        token = Token("abc123"),
        accountApi =
          AccountApiImpl(
            client = testHttpClient(mockEngine),
            serverUrl = ServerUrl(Https, "website.com"),
          ),
        contexts = TestCoroutineContexts(unconfinedDispatcher),
      )
      .submit(password = Password("new"), currentPassword = Password("old"))
}

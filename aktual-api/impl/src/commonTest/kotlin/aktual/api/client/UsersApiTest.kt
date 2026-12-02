package aktual.api.client

import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId
import aktual.core.model.AktualJson
import aktual.test.AdminResponses
import aktual.test.emptyMockEngine
import aktual.test.latestRequest
import aktual.test.latestRequestUrl
import aktual.test.respondJson
import aktual.test.testHttpClient
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class UsersApiTest {
  private lateinit var mockEngine: MockEngine.Queue
  private lateinit var api: UsersApi

  @BeforeTest
  fun before() {
    mockEngine = emptyMockEngine()
    api =
      UsersApiImpl(
        client = testHttpClient(mockEngine, AktualJson),
        serverUrl = SERVER_URL,
        token = TOKEN,
      )
  }

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  @Test
  fun `List users`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_LIST_200) }

    val response = api.list()

    val request = mockEngine.latestRequest()
    assertThat(request.method).isEqualTo(Get)
    assertThat(request.headers[AktualHeaders.TOKEN]).isEqualTo(TOKEN.value)
    assertThat(mockEngine.latestRequestUrl()).isEqualTo("https://test.server.com/admin/users")
    assertThat(response)
      .isEqualTo(
        AdminResponse.Success(
          listOf(
            User(
              id = ALICE,
              userName = "alice",
              displayName = "Alice",
              isEnabled = true,
              isOwner = true,
              role = Admin,
            ),
            User(
              id = BOB,
              userName = "bob",
              displayName = null,
              isEnabled = false,
              isOwner = false,
              role = null,
            ),
          ),
        ),
      )
  }

  @Test
  fun `HTML response is unsupported`() = runTest {
    mockEngine += {
      respond(
        content = "<!doctype html><html></html>",
        headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8"),
      )
    }

    assertThat(api.list()).isEqualTo(Unsupported)
  }

  @Test
  fun `Create user`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_CREATE_200) }

    val response =
      api.create(
        CreateUserRequest(userName = "bob", displayName = null, isEnabled = true, role = Basic),
      )

    assertThat(mockEngine.latestRequest().method).isEqualTo(Post)
    assertThat(mockEngine.latestRequestUrl()).isEqualTo("https://test.server.com/admin/users")
    assertThat(mockEngine.latestRequest().body)
      .isInstanceOf<TextContent>()
      .prop(TextContent::text)
      .isEqualTo("""{"userName":"bob","enabled":true,"role":"BASIC"}""")
    assertThat(response).isEqualTo(AdminResponse.Success(BOB))
  }

  @Test
  fun `Create duplicate user`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_CREATE_EXISTS_400, status = BadRequest) }

    val response =
      api.create(
        CreateUserRequest(userName = "bob", displayName = null, isEnabled = true, role = Basic),
      )

    assertThat(response).isEqualTo(AdminResponse.Failed(UserAlreadyExists))
  }

  @Test
  fun `Create as non-admin`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_FORBIDDEN_403, status = Forbidden) }

    val response =
      api.create(
        CreateUserRequest(userName = "bob", displayName = null, isEnabled = true, role = Basic),
      )

    assertThat(response).isEqualTo(AdminResponse.Failed(Forbidden))
  }

  @Test
  fun `Update user`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_UPDATE_200) }

    val response =
      api.update(
        UpdateUserRequest(
          id = BOB,
          userName = "bob",
          displayName = "Bob",
          isEnabled = false,
          role = Admin,
        ),
      )

    assertThat(mockEngine.latestRequest().method).isEqualTo(Patch)
    assertThat(mockEngine.latestRequestUrl()).isEqualTo("https://test.server.com/admin/users")
    assertThat(mockEngine.latestRequest().body)
      .isInstanceOf<TextContent>()
      .prop(TextContent::text)
      .isEqualTo(
        """{"id":"${BOB.value}","userName":"bob","displayName":"Bob","enabled":false,"role":"ADMIN"}""",
      )
    assertThat(response).isEqualTo(AdminResponse.Success(BOB))
  }

  @Test
  fun `Update missing user`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_UPDATE_MISSING_400, status = BadRequest) }

    val response =
      api.update(
        UpdateUserRequest(
          id = BOB,
          userName = "bob",
          displayName = null,
          isEnabled = true,
          role = Basic,
        ),
      )

    assertThat(response).isEqualTo(AdminResponse.Failed(CannotFindUserToUpdate))
  }

  @Test
  fun `Delete users`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_DELETE_200) }

    val response = api.delete(listOf(BOB))

    assertThat(mockEngine.latestRequest().method).isEqualTo(Delete)
    assertThat(mockEngine.latestRequestUrl()).isEqualTo("https://test.server.com/admin/users")
    assertThat(mockEngine.latestRequest().body)
      .isInstanceOf<TextContent>()
      .prop(TextContent::text)
      .isEqualTo("""{"ids":["${BOB.value}"]}""")
    assertThat(response).isEqualTo(AdminResponse.Success(Unit))
  }

  @Test
  fun `Delete including the owner`() = runTest {
    mockEngine += { respondJson(AdminResponses.USERS_DELETE_PARTIAL_400, status = BadRequest) }

    val response = api.delete(listOf(ALICE, BOB))

    assertThat(response).isEqualTo(AdminResponse.Failed(NotAllDeleted))
  }

  companion {
    private val ALICE = UserId("3f2a1b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b")
    private val BOB = UserId("9e8d7c6b-5a4f-4e3d-8c2b-1a0f9e8d7c6b")
  }
}

package aktual.api.client

import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.UserAccess
import aktual.api.model.admin.UserId
import aktual.budget.model.BudgetId
import aktual.core.model.AktualJson
import aktual.core.model.BudgetServer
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

class UserAccessApiTest {
  private lateinit var mockEngine: MockEngine.Queue
  private lateinit var api: UserAccessApi

  @BeforeTest
  fun before() {
    mockEngine = emptyMockEngine()
    api =
      UserAccessApiImpl(
        client = testHttpClient(mockEngine, AktualJson),
        server = BudgetServer.Remote(SERVER_URL, TOKEN),
      )
  }

  @AfterTest
  fun after() {
    mockEngine.close()
  }

  @Test
  fun `List access`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_LIST_200) }

    val response = api.list(BUDGET)

    val request = mockEngine.latestRequest()
    assertThat(request.method).isEqualTo(Get)
    assertThat(request.headers[AktualHeaders.TOKEN]).isEqualTo(TOKEN.value)
    assertThat(mockEngine.latestRequestUrl())
      .isEqualTo("https://test.server.com/admin/access?fileId=${BUDGET.value}")
    assertThat(response)
      .isEqualTo(
        AdminResponse.Success(
          listOf(
            UserAccess(userId = ALICE, userName = "alice", displayName = "Alice", ownerId = ALICE),
            UserAccess(userId = BOB, userName = "bob", displayName = null, ownerId = ALICE),
          ),
        ),
      )
  }

  @Test
  fun `List access without permission`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_FORBIDDEN_403, status = Forbidden) }

    assertThat(api.list(BUDGET)).isEqualTo(AdminResponse.Failed(Forbidden))
  }

  @Test
  fun `List access for unknown budget`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_INVALID_FILE_404, status = NotFound) }

    assertThat(api.list(BUDGET)).isEqualTo(AdminResponse.Failed(InvalidFileId))
  }

  @Test
  fun `HTML response is unsupported`() = runTest {
    mockEngine += {
      respond(
        content = "<!doctype html><html></html>",
        headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8"),
      )
    }

    assertThat(api.list(BUDGET)).isEqualTo(Unsupported)
  }

  @Test
  fun `List users`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_USERS_200) }

    val response = api.users(BUDGET)

    assertThat(mockEngine.latestRequest().method).isEqualTo(Get)
    assertThat(mockEngine.latestRequestUrl())
      .isEqualTo("https://test.server.com/admin/access/users?fileId=${BUDGET.value}")
    assertThat(response)
      .isEqualTo(
        AdminResponse.Success(
          listOf(
            AccessUser(
              userId = ALICE,
              userName = "alice",
              displayName = "Alice",
              hasAccess = true,
              isOwner = true,
            ),
            AccessUser(
              userId = BOB,
              userName = "bob",
              displayName = null,
              hasAccess = false,
              isOwner = false,
            ),
          ),
        ),
      )
  }

  @Test
  fun `List users without permission`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_FILE_DENIED_400, status = BadRequest) }

    assertThat(api.users(BUDGET)).isEqualTo(AdminResponse.Failed(FileDenied))
  }

  @Test
  fun `Grant access`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_OK_200) }

    val response = api.grant(BUDGET, BOB)

    assertThat(mockEngine.latestRequest().method).isEqualTo(Post)
    assertThat(mockEngine.latestRequestUrl()).isEqualTo("https://test.server.com/admin/access")
    assertThat(mockEngine.latestRequest().body)
      .isInstanceOf<TextContent>()
      .prop(TextContent::text)
      .isEqualTo("""{"fileId":"${BUDGET.value}","userId":"${BOB.value}"}""")
    assertThat(response).isEqualTo(AdminResponse.Success(Unit))
  }

  @Test
  fun `Grant access twice`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_ALREADY_GRANTED_400, status = BadRequest) }

    assertThat(api.grant(BUDGET, BOB)).isEqualTo(AdminResponse.Failed(UserAlreadyHasAccess))
  }

  @Test
  fun `Revoke access`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_DELETE_200) }

    val response = api.revoke(BUDGET, listOf(BOB))

    assertThat(mockEngine.latestRequest().method).isEqualTo(Delete)
    assertThat(mockEngine.latestRequestUrl())
      .isEqualTo("https://test.server.com/admin/access?fileId=${BUDGET.value}")
    assertThat(mockEngine.latestRequest().body)
      .isInstanceOf<TextContent>()
      .prop(TextContent::text)
      .isEqualTo("""{"ids":["${BOB.value}"]}""")
    assertThat(response).isEqualTo(AdminResponse.Success(Unit))
  }

  @Test
  fun `Revoke access partially fails`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_DELETE_PARTIAL_400, status = BadRequest) }

    assertThat(api.revoke(BUDGET, listOf(ALICE, BOB)))
      .isEqualTo(AdminResponse.Failed(NotAllDeleted))
  }

  @Test
  fun `Transfer ownership`() = runTest {
    mockEngine += { respondJson(AdminResponses.ACCESS_OK_200) }

    val response = api.transferOwnership(BUDGET, BOB)

    assertThat(mockEngine.latestRequest().method).isEqualTo(Post)
    assertThat(mockEngine.latestRequestUrl())
      .isEqualTo("https://test.server.com/admin/access/transfer-ownership")
    assertThat(mockEngine.latestRequest().body)
      .isInstanceOf<TextContent>()
      .prop(TextContent::text)
      .isEqualTo("""{"fileId":"${BUDGET.value}","newUserId":"${BOB.value}"}""")
    assertThat(response).isEqualTo(AdminResponse.Success(Unit))
  }

  @Test
  fun `Transfer ownership to missing user`() = runTest {
    mockEngine += {
      respondJson(AdminResponses.ACCESS_TRANSFER_MISSING_USER_400, status = BadRequest)
    }

    assertThat(api.transferOwnership(BUDGET, BOB)).isEqualTo(AdminResponse.Failed(NewUserNotFound))
  }

  private companion object {
    val BUDGET = BudgetId("a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d")
    val ALICE = UserId("3f2a1b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b")
    val BOB = UserId("9e8d7c6b-5a4f-4e3d-8c2b-1a0f9e8d7c6b")
  }
}

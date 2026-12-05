package aktual.api.client

import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.DeleteUsersData
import aktual.api.model.admin.DeleteUsersRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId
import aktual.api.model.admin.UserIdData
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.di.LoggedInScope
import dev.zacsweers.metro.ContributesBinding
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType.Application.Json
import io.ktor.http.contentType

@ContributesBinding(LoggedInScope::class)
class UsersApiImpl
internal constructor(
  @param:AktualClient private val client: HttpClient,
  private val serverUrl: ServerUrl,
  private val token: Token,
) : UsersApi {
  override suspend fun list(): AdminResponse<List<User>> =
    parseAdminList<User>(client.get { request() })

  override suspend fun create(request: CreateUserRequest): AdminResponse<UserId> {
    val response = client.post {
      request()
      contentType(Json)
      setBody(request)
    }
    return parseAdmin<UserIdData>(response).map(UserIdData::id)
  }

  override suspend fun update(request: UpdateUserRequest): AdminResponse<UserId> {
    val response = client.patch {
      request()
      contentType(Json)
      setBody(request)
    }
    return parseAdmin<UserIdData>(response).map(UserIdData::id)
  }

  override suspend fun delete(ids: List<UserId>): AdminResponse<Unit> {
    val response = client.delete {
      request()
      contentType(Json)
      setBody(DeleteUsersRequest(ids))
    }
    return parseAdmin<DeleteUsersData>(response).map {}
  }

  private fun HttpRequestBuilder.request() {
    url(serverUrl, ADMIN, USERS)
    header(AktualHeaders.TOKEN, token.value)
    // Refusals like a duplicate username come back as 4xx with the usual JSON envelope
    expectSuccess = false
  }

  private companion object {
    const val ADMIN = "admin"
    const val USERS = "users"
  }
}

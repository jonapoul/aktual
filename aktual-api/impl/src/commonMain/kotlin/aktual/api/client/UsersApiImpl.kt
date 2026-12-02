package aktual.api.client

import aktual.api.model.account.FailureReason
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.AdminResponse.Failed
import aktual.api.model.admin.AdminResponse.Success
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.DeleteUsersData
import aktual.api.model.admin.DeleteUsersRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId
import aktual.api.model.admin.UserIdData
import aktual.api.model.banksync.BankSyncEnvelope
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.di.LoggedInScope
import dev.zacsweers.metro.ContributesBinding
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType.Application.Json
import io.ktor.http.contentType
import io.ktor.http.isSuccess

@ContributesBinding(LoggedInScope::class)
class UsersApiImpl
internal constructor(
  @param:AktualClient private val client: HttpClient,
  private val serverUrl: ServerUrl,
  private val token: Token,
) : UsersApi {
  override suspend fun list(): AdminResponse<List<User>> {
    val response = client.get { request() }
    // Listing has no envelope, just the array
    return if (response.isJson() && response.status.isSuccess()) {
      Success(response.body<List<User>>())
    } else {
      parse<List<User>>(response)
    }
  }

  override suspend fun create(request: CreateUserRequest): AdminResponse<UserId> {
    val response = client.post {
      request()
      contentType(Json)
      setBody(request)
    }
    return parse<UserIdData>(response).map(UserIdData::id)
  }

  override suspend fun update(request: UpdateUserRequest): AdminResponse<UserId> {
    val response = client.patch {
      request()
      contentType(Json)
      setBody(request)
    }
    return parse<UserIdData>(response).map(UserIdData::id)
  }

  override suspend fun delete(ids: List<UserId>): AdminResponse<Unit> {
    val response = client.delete {
      request()
      contentType(Json)
      setBody(DeleteUsersRequest(ids))
    }
    return parse<DeleteUsersData>(response).map {}
  }

  private suspend inline fun <reified T> parse(response: HttpResponse): AdminResponse<T> {
    // Servers without these endpoints serve the web app's HTML instead
    if (!response.isJson()) return Unsupported
    val envelope = response.body<BankSyncEnvelope<T>>()
    val data = envelope.data
    return if (envelope.isOk && data != null) {
      Success(data)
    } else {
      Failed(envelope.reason?.let(::FailureReason))
    }
  }

  private fun HttpResponse.isJson(): Boolean = contentType()?.match(Json) == true

  private inline fun <T, R> AdminResponse<T>.map(transform: (T) -> R): AdminResponse<R> =
    when (this) {
      is Success -> Success(transform(data))
      is Failed -> Failed(reason)
      Unsupported -> Unsupported
    }

  private fun HttpRequestBuilder.request() {
    url(serverUrl, ADMIN, USERS)
    header(AktualHeaders.TOKEN, token.value)
    // Refusals like a duplicate username come back as 4xx with the usual JSON envelope
    expectSuccess = false
  }

  companion {
    private const val ADMIN = "admin"
    private const val USERS = "users"
  }
}

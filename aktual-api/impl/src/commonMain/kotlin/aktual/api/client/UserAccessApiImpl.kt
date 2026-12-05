package aktual.api.client

import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.DeleteUsersData
import aktual.api.model.admin.DeleteUsersRequest
import aktual.api.model.admin.GrantAccessRequest
import aktual.api.model.admin.TransferOwnershipRequest
import aktual.api.model.admin.UserAccess
import aktual.api.model.admin.UserId
import aktual.budget.model.BudgetId
import aktual.core.model.BudgetServer
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType.Application.Json
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject

@ContributesBinding(BudgetScope::class)
class UserAccessApiImpl
internal constructor(
  @param:AktualClient private val client: HttpClient,
  private val server: BudgetServer,
) : UserAccessApi {
  override suspend fun list(budgetId: BudgetId): AdminResponse<List<UserAccess>> =
    parseAdminList<UserAccess>(client.get { request(budgetId) })

  override suspend fun users(budgetId: BudgetId): AdminResponse<List<AccessUser>> =
    parseAdminList<AccessUser>(client.get { request(budgetId, USERS) })

  override suspend fun grant(budgetId: BudgetId, userId: UserId): AdminResponse<Unit> {
    val response = client.post {
      request(budgetId = null)
      contentType(Json)
      setBody(GrantAccessRequest(budgetId, userId))
    }
    return parseAdmin<JsonObject>(response).map {}
  }

  override suspend fun revoke(budgetId: BudgetId, userIds: List<UserId>): AdminResponse<Unit> {
    val response = client.delete {
      request(budgetId)
      contentType(Json)
      setBody(DeleteUsersRequest(userIds))
    }
    return parseAdmin<DeleteUsersData>(response).map {}
  }

  override suspend fun transferOwnership(
    budgetId: BudgetId,
    newOwner: UserId,
  ): AdminResponse<Unit> {
    val response = client.post {
      request(budgetId = null, TRANSFER_OWNERSHIP)
      contentType(Json)
      setBody(TransferOwnershipRequest(budgetId, newOwner))
    }
    return parseAdmin<JsonObject>(response).map {}
  }

  private fun HttpRequestBuilder.request(budgetId: BudgetId?, vararg segments: String) {
    val remote = server.remote()
    url(remote.url, ADMIN, ACCESS, *segments)
    budgetId?.let { parameter(FILE_ID, it.value) }
    header(AktualHeaders.TOKEN, remote.token.value)
    // Refusals like a user who already has access come back as 4xx with the usual JSON envelope
    expectSuccess = false
  }

  private companion object {
    const val ADMIN = "admin"
    const val ACCESS = "access"
    const val USERS = "users"
    const val TRANSFER_OWNERSHIP = "transfer-ownership"
    const val FILE_ID = "fileId"
  }
}

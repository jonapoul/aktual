package aktual.users.vm

import aktual.api.client.UsersApi
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId

internal class FakeUsersApi : UsersApi {
  var listResponse: AdminResponse<List<User>> = AdminResponse.Success(emptyList())
  var createResponse: AdminResponse<UserId> = AdminResponse.Success(UserId("new-id"))
  var updateResponse: AdminResponse<UserId>? = null
  var deleteResponse: AdminResponse<Unit> = AdminResponse.Success(Unit)

  val created: MutableList<CreateUserRequest> = []
  val updated: MutableList<UpdateUserRequest> = []
  val deleted: MutableList<List<UserId>> = []

  override suspend fun list() = listResponse

  override suspend fun create(request: CreateUserRequest): AdminResponse<UserId> {
    created += request
    return createResponse
  }

  override suspend fun update(request: UpdateUserRequest): AdminResponse<UserId> {
    updated += request
    return updateResponse ?: AdminResponse.Success(request.id)
  }

  override suspend fun delete(ids: List<UserId>): AdminResponse<Unit> {
    deleted += ids
    return deleteResponse
  }
}

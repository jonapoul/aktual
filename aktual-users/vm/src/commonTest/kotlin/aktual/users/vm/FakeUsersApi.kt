package aktual.users.vm

import aktual.api.client.UsersApi
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId

internal class FakeUsersApi : UsersApi {
  var listResponse: AdminResponse<List<User>> = AdminResponse.Success(emptyList())

  override suspend fun list() = listResponse

  override suspend fun create(request: CreateUserRequest) = error("Not used")

  override suspend fun update(request: UpdateUserRequest) = error("Not used")

  override suspend fun delete(ids: List<UserId>) = error("Not used")
}

package aktual.api.client

import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId

/**
 * Lists and manages the server's users. Any signed-in user can list them, but only admins can
 * change them. Only useful on multi-user (OpenID) servers.
 *
 * See packages/sync-server/src/app-admin.ts
 */
interface UsersApi {
  suspend fun list(): AdminResponse<List<User>>

  suspend fun create(request: CreateUserRequest): AdminResponse<UserId>

  suspend fun update(request: UpdateUserRequest): AdminResponse<UserId>

  // The server skips the owner, so including them fails with NotAllDeleted
  suspend fun delete(ids: List<UserId>): AdminResponse<Unit>
}

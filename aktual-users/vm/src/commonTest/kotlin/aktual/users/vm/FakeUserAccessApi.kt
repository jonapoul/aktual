package aktual.users.vm

import aktual.api.client.UserAccessApi
import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.UserAccess
import aktual.budget.model.BudgetId
import aktual.core.model.UserId

internal class FakeUserAccessApi : UserAccessApi {
  var usersResponse: AdminResponse<List<AccessUser>> = AdminResponse.Success(emptyList())
  var grantResponse: AdminResponse<Unit> = AdminResponse.Success(Unit)
  var revokeResponse: AdminResponse<Unit> = AdminResponse.Success(Unit)
  var transferResponse: AdminResponse<Unit> = AdminResponse.Success(Unit)

  val granted = mutableListOf<Pair<BudgetId, UserId>>()
  val revoked = mutableListOf<Pair<BudgetId, List<UserId>>>()
  val transferred = mutableListOf<Pair<BudgetId, UserId>>()

  override suspend fun list(budgetId: BudgetId): AdminResponse<List<UserAccess>> = error("Unused")

  override suspend fun users(budgetId: BudgetId) = usersResponse

  override suspend fun grant(budgetId: BudgetId, userId: UserId): AdminResponse<Unit> {
    granted += budgetId to userId
    return grantResponse
  }

  override suspend fun revoke(budgetId: BudgetId, userIds: List<UserId>): AdminResponse<Unit> {
    revoked += budgetId to userIds
    return revokeResponse
  }

  override suspend fun transferOwnership(
    budgetId: BudgetId,
    newOwner: UserId,
  ): AdminResponse<Unit> {
    transferred += budgetId to newOwner
    return transferResponse
  }
}

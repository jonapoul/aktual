package aktual.api.client

import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.UserAccess
import aktual.api.model.admin.UserId
import aktual.budget.model.BudgetId

/**
 * Lists and changes who can open a budget on the server, and who owns it. Only the budget's owner
 * or an admin can use these. Only useful on multi-user (OpenID) servers.
 *
 * See the /access endpoints in packages/sync-server/src/app-admin.ts
 */
interface UserAccessApi {
  suspend fun list(budgetId: BudgetId): AdminResponse<List<UserAccess>>

  // Every enabled user, flagged with whether they have access and whether they own the budget
  suspend fun users(budgetId: BudgetId): AdminResponse<List<AccessUser>>

  suspend fun grant(budgetId: BudgetId, userId: UserId): AdminResponse<Unit>

  suspend fun revoke(budgetId: BudgetId, userIds: List<UserId>): AdminResponse<Unit>

  suspend fun transferOwnership(budgetId: BudgetId, newOwner: UserId): AdminResponse<Unit>
}

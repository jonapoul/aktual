package aktual.budget.navrail.vm

import aktual.api.client.UserAccessApi
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.SyncState
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.SyncStateHolder
import aktual.core.model.BudgetServer
import aktual.core.utils.runCatchingCancellable
import aktual.log
import aktual.users.domain.CurrentUser
import aktual.users.domain.CurrentUserHolder
import aktual.users.domain.OwnershipChanges
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

@Inject
internal class DrawerHeaderLoader(
  private val localPreferences: BudgetLocalPreferences,
  private val server: BudgetServer,
  private val userAccessApi: UserAccessApi,
  private val syncStateHolder: SyncStateHolder,
  private val currentUser: CurrentUserHolder,
  private val ownershipChanges: OwnershipChanges,
) {
  fun launchIn(scope: CoroutineScope): StateFlow<DrawerHeaderState> =
    scope.launchMolecule(Immediate) {
      val budgetName by remember { localPreferences.observe(BudgetName) }.collectAsState()
      val cloudFileId by remember { localPreferences.observe(CloudFileId) }.collectAsState()
      val syncState by syncStateHolder.collectAsState()
      val user by currentUser.collectAsState()
      val remote = server as? Remote
      val ownershipVersion by ownershipChanges.collectAsState()
      val canManageAccess by
        produceState(initialValue = false, remote, cloudFileId, user, ownershipVersion) {
          value = canManageAccess(remote, cloudFileId, user)
        }
      DrawerHeaderState(
        budgetName = budgetName,
        serverHost = remote?.url?.baseUrl,
        // Keys can't manage other keys, and the budget needs to be on the server
        canManageApiKeys = remote != null && !remote.token.isApiKey && cloudFileId != null,
        // Upstream offers it from the user menu, so it doesn't need the budget on the server
        canManageUsers = remote != null && user?.canManageUsers == true,
        canManageAccess = canManageAccess,
        passwordNeedsUpgrade = remote != null && user?.passwordNeedsUpgrade == true,
        canUpload = remote != null && cloudFileId == null,
        syncStatus =
          syncStatus(hasServer = remote != null, isSynced = cloudFileId != null, syncState),
      )
    }

  // Upstream offers it to admins and the budget's owner. An open budget doesn't know its owner, but
  // the server only lists access for the owner or an admin, so ask it
  private suspend fun canManageAccess(
    remote: BudgetServer.Remote?,
    budget: BudgetId?,
    user: CurrentUser?,
  ): Boolean {
    if (remote == null || budget == null || user?.isMultiUser != true) return false
    if (user.isAdmin) return true
    return runCatchingCancellable(
      attempt = { userAccessApi.list(budget) is Success },
      onFailure = { e ->
        log.w(e) { "Failed checking budget access" }
        false
      },
    )
  }

  private fun syncStatus(
    hasServer: Boolean,
    isSynced: Boolean,
    state: SyncState,
  ): SidebarSyncStatus =
    when {
      !hasServer -> Demo
      !isSynced -> LocalOnly
      else ->
        when (state) {
          is Failure -> SyncError
          Syncing -> Syncing
          Inactive -> Synced
        }
    }
}

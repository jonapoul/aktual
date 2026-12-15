package aktual.budget.navrail.vm

import aktual.api.client.UserAccessApi
import aktual.budget.db.dao.SyncHistoryDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.SyncHistory
import aktual.budget.model.SyncState
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.SyncHistoryHolder
import aktual.budget.utils.SyncStateHolder
import aktual.core.model.BudgetServer
import aktual.core.model.PingStateHolder
import aktual.core.utils.runSuspendCatching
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
  private val syncHistoryHolder: SyncHistoryHolder,
  private val syncHistoryDao: SyncHistoryDao,
  private val pingStateHolder: PingStateHolder,
) {
  fun launchIn(scope: CoroutineScope): StateFlow<DrawerHeaderState> =
    scope.launchMolecule(Immediate) {
      val budgetName by remember { localPreferences.observe(BudgetName) }.collectAsState()
      val cloudFileId by remember { localPreferences.observe(CloudFileId) }.collectAsState()
      val syncState by syncStateHolder.collectAsState()
      val pingState by pingStateHolder.collectAsState()
      val user by currentUser.collectAsState()
      val remote = server as? Remote
      val ownershipVersion by ownershipChanges.collectAsState()
      val canManageAccess by
        produceState(initialValue = false, remote, cloudFileId, user, ownershipVersion) {
          value = canManageAccess(remote, cloudFileId, user)
        }
      val groupId by remember { localPreferences.observe(GroupId) }.collectAsState()
      val syncHistory by syncHistoryHolder.collectAsState()
      // Resetting sync from a budget that's out of step would overwrite the server's newer copy
      val isInSync = remote != null && syncState == Inactive && syncHistory.lastSyncSucceeded()
      val largeGroupId by
        produceState<String?>(initialValue = null, isInSync, groupId, syncHistory.lastSuccess) {
          value = groupId.takeIf { isInSync && hasLargeSyncHistory() }
        }
      // The server only lets the owner or an admin reset sync, or anyone on a single-user server
      val canResetSync = canManageAccess || cloudFileId != null && user?.isMultiUser == false
      DrawerHeaderState(
        budgetName = budgetName,
        serverHost = remote?.url?.baseUrl,
        // Keys can't manage other keys, and the budget needs to be on the server
        canManageApiKeys = remote != null && !remote.token.isApiKey && cloudFileId != null,
        // Upstream offers it from the user menu, so it doesn't need the budget on the server
        canManageUsers = remote != null && user?.canManageUsers == true,
        canManageAccess = canManageAccess,
        canChangePassword = remote != null && user?.canChangePassword == true,
        passwordNeedsUpgrade = remote != null && user?.passwordNeedsUpgrade == true,
        canUpload = remote != null && cloudFileId == null,
        // A count from before a reset never shows for the budget after it
        syncHistoryIsLarge = canResetSync && isInSync && groupId != null && largeGroupId == groupId,
        syncStatus =
          syncStatus(
            hasServer = remote != null,
            isSynced = cloudFileId != null,
            isConnected = pingState != Failure,
            state = syncState,
          ),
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
    return runSuspendCatching { userAccessApi.list(budget) is Success }
      .onFailure { e -> log.w(e) { "Failed checking budget access" } }
      .getOrDefault(false)
  }

  private suspend fun hasLargeSyncHistory(): Boolean = runSuspendCatching {
    syncHistoryDao.messageCount() > MESSAGE_COUNT_THRESHOLD
  }
    .onFailure { e -> log.w(e) { "Failed counting sync messages" } }
    .getOrDefault(false)

  private fun SyncHistory.lastSyncSucceeded(): Boolean {
    val success = lastSuccess ?: return false
    return lastFailure.let { failure -> failure == null || failure.time < success }
  }

  private fun syncStatus(
    hasServer: Boolean,
    isSynced: Boolean,
    isConnected: Boolean,
    state: SyncState,
  ): SidebarSyncStatus =
    when {
      !hasServer -> Demo
      !isSynced -> LocalOnly
      // Syncs fail while the server is unreachable, and this says why
      !isConnected && state != Syncing -> Disconnected
      else ->
        when (state) {
          is Failure -> SyncError
          Syncing -> Syncing
          Inactive -> Synced
        }
    }

  private companion object {
    // Each message adds about 350 bytes to the file (60 zipped), slowing down uploads, downloads
    // and backups. Near 800,000 the upload passes the server's default 50 MB limit, so warn at half
    const val MESSAGE_COUNT_THRESHOLD = 400_000L
  }
}

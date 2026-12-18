package aktual.budget.navrail.vm

import androidx.compose.runtime.Immutable

@Immutable
value class DrawerHeaderState(
  val budgetName: String?,
  val serverHost: String?,
  val canManageApiKeys: Boolean = false,
  val canChangePassword: Boolean = false,
  val canManageUsers: Boolean = false,
  val canManageAccess: Boolean = false,
  val passwordNeedsUpgrade: Boolean = false,
  val canUpload: Boolean = false,
  val syncHistoryIsLarge: Boolean = false,
  val syncStatus: SidebarSyncStatus = Synced,
) {
  val isDemo: Boolean
    get() = serverHost == null
}

// packages/desktop-client/src/components/sidebar/redesign/SyncStatusLine.tsx
enum class SidebarSyncStatus {
  Demo,
  LocalOnly,
  Syncing,
  Disconnected,
  SyncError,
  Synced,
}
